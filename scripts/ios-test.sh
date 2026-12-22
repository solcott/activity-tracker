#!/usr/bin/env bash
# Runs the iOS app's Swift tests (iosApp/iosAppTests) as several test processes at once, each on a simulator of its own, after one
# build. Nearly all of a run is the snapshot suites drawing some 3,200 images one after another on one main thread, so one process
# takes over 20 minutes however many cores the Mac has, and xcodebuild's own parallel testing runs a Swift Testing bundle on one
# simulator clone all the same.
#
#   scripts/ios-test.sh              build, then test in IOS_TEST_SHARDS (default 4) processes
#   scripts/ios-test.sh -n 6         in six
#   scripts/ios-test.sh --no-build   test the last build again
#
# The tests run in another time zone than the Mac's (Asia/Tokyo, or the one TEST_RUNNER_TZ names), so a view or a test that reads the
# device's zone instead of the samples' clock fails here, not only on a Mac or a runner somewhere else.
#
# The simulators are its own ("ActivityTracker tests 1" and up), of the iOS version the snapshot references were recorded on
# (Snapshots.recordedOn), created when missing. It shuts down the ones it booted when it ends. Every checkout uses the same ones, so
# a second run on this Mac waits for the first to end.
# The snapshot suites are spread by how many references each has. The first process runs everything the others weren't given, so
# a new suite or a test that isn't a snapshot is never left out. Logs and result bundles: iosApp/build/ios-test.
set -euo pipefail
cd "$(dirname "$0")/.."

die() {
  echo "ios-test: $*" >&2
  exit 1
}

shards=${IOS_TEST_SHARDS:-4}
build=true
while (($# > 0)); do
  case $1 in
    -n)
      shards=${2:-}
      shift
      ;;
    --no-build) build=false ;;
    *) die "unknown argument '$1' (see the top of $0)" ;;
  esac
  shift
done
[[ $shards =~ ^[1-9][0-9]*$ ]] || die "the number of processes must be 1 or more, not '$shards'"
[[ $(uname) == Darwin ]] || die "the iOS tests need a Mac"
command -v jq >/dev/null || die "jq not installed"

tests=iosApp/iosAppTests
references=$tests/__Snapshots__
out=iosApp/build/ios-test
xcode=(xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator)

# xcodebuild hands a TEST_RUNNER_ variable to the test process without its prefix.
export TEST_RUNNER_TZ=${TEST_RUNNER_TZ:-Asia/Tokyo}
[[ -f /usr/share/zoneinfo/$TEST_RUNNER_TZ ]] || die "TEST_RUNNER_TZ names no time zone: '$TEST_RUNNER_TZ'"

# The snapshot suites, heaviest first, as "<references> <suite>". A references folder is named after the test file, so a suite counts
# only where that file declares a type of the same name; any other stays with the first process.
suites=$(
  for dir in "$references"/*/; do
    suite=$(basename "$dir")
    if grep -qE "^(final )?(struct|class|actor|enum) $suite\b" "$tests/$suite.swift" 2>/dev/null; then
      echo "$(find "$dir" -name '*.png' | wc -l | tr -d ' ') $suite"
    fi
  done | sort -k1,1nr -k2,2
)
count=$(grep -c . <<<"$suites" || true)
((count > 0)) || die "no snapshot suite found under $references"
((shards <= count)) || shards=$count

# Each suite goes to the process with the fewest references so far. Processes 2 and up are told their suites; the first is told to
# skip those, and so runs its own share and whatever isn't listed here.
load=()
args=()
for ((i = 0; i < shards; i++)); do
  load[i]=0
  args[i]=""
done
while read -r weight suite; do
  lightest=0
  for ((i = 1; i < shards; i++)); do
    ((load[i] < load[lightest])) && lightest=$i
  done
  load[lightest]=$((load[lightest] + weight))
  if ((lightest > 0)); then
    args[lightest]+="-only-testing:iosAppTests/$suite "
    args[0]+="-skip-testing:iosAppTests/$suite "
  fi
done <<<"$suites"

# The runtime the references were recorded on, and this script's simulators of it.
version=$(sed -nE 's/.*recordedOn = \(major: ([0-9]+), minor: ([0-9]+)\).*/\1-\2/p' "$tests/Snapshots.swift")
[[ -n $version ]] || die "no Snapshots.recordedOn in $tests/Snapshots.swift"
runtime=$(xcrun simctl list runtimes available --json |
  jq -r --arg suffix ".iOS-$version" '[.runtimes[] | select(.identifier | endswith($suffix))][0].identifier // empty')
[[ -n $runtime ]] ||
  die "no iOS ${version/-/.} simulator runtime, which the snapshot references need: add it in Xcode's Settings, under Components"

# A simulator's boot can stall for good: it shows as booted, but its display server never comes up, so a test process waits on it for
# ever. One that hasn't finished booting in boot_timeout seconds is shut down and booted again. Several booting at once is what stalls
# them (each starts hundreds of processes), so they boot one after another: four take about a minute that way.
boot_timeout=60
boot() {
  local id=$1 attempt waiter=""
  trap '[[ -n $waiter ]] && kill "$waiter" 2>/dev/null; exit 143' TERM
  for attempt in 1 2 3 4; do
    xcrun simctl boot "$id" >/dev/null 2>&1 || true
    xcrun simctl bootstatus "$id" >/dev/null 2>&1 &
    waiter=$!
    for ((waited = 0; waited < boot_timeout; waited++)); do
      kill -0 "$waiter" 2>/dev/null || break
      sleep 1
    done
    if ! kill -0 "$waiter" 2>/dev/null && wait "$waiter"; then
      return 0
    fi
    kill "$waiter" 2>/dev/null || true
    wait "$waiter" 2>/dev/null || true
    echo "ios-test: the simulator $id stalled booting (attempt $attempt); booting it again" >&2
    xcrun simctl shutdown "$id" >/dev/null 2>&1 || true
  done
  echo "ios-test: the simulator $id did not boot: delete it (xcrun simctl delete) and run again" >&2
  return 1
}
boot_all() {
  local id
  for id in "$@"; do
    boot "$id" || return 1
  done
}

simulators=()
booted=()
boots=""
pids=()
# shellcheck disable=SC2329 # invoked by the traps below
finish() {
  local pid id
  for pid in $boots ${pids[@]+"${pids[@]}"}; do
    kill "$pid" 2>/dev/null || true
  done
  for id in ${booted[@]+"${booted[@]}"}; do
    xcrun simctl shutdown "$id" >/dev/null 2>&1 || true
  done
}
trap finish EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

# One run at a time on this Mac: two would install the app over each other's and shut down each other's simulators. The lock is on file
# descriptor 9, so it goes with this script however it ends. What the script starts in the background closes it (9>&-), or a process
# that outlives the script would keep the lock.
exec 9>"$HOME/Library/Caches/activitytracker-ios-test.lock"
waiting=false
while true; do
  status=0
  lockf -s -t 2 9 || status=$?
  ((status != 0)) || break
  # 75 is the timeout: another run holds it.
  ((status == 75)) || die "could not lock the test simulators (lockf exit $status)"
  $waiting || echo "ios-test: waiting for another run of the iOS tests on this Mac to end" >&2
  waiting=true
done

for ((i = 0; i < shards; i++)); do
  name="ActivityTracker tests $((i + 1))"
  found=$(xcrun simctl list devices --json |
    jq -r --arg runtime "$runtime" --arg name "$name" '[.devices[$runtime][]? | select(.name == $name)][0] | "\(.udid // "") \(.state // "")"')
  id=${found%% *}
  if [[ -z $id ]]; then
    id=$(xcrun simctl create "$name" com.apple.CoreSimulator.SimDeviceType.iPhone-17 "$runtime")
    echo "ios-test: created the simulator '$name'"
  fi
  simulators[i]=$id
  [[ $found == *" Booted" ]] || booted+=("$id")
done
# Started now, so they boot, and what each starts settles, while the app builds.
boot_all "${simulators[@]}" 9>&- &
boots=$!

mkdir -p "$out"
if $build; then
  echo "ios-test: building the app and its tests ($out/build.log)"
  "${xcode[@]}" -destination "platform=iOS Simulator,id=${simulators[0]}" CODE_SIGN_IDENTITY=- build-for-testing >"$out/build.log" 2>&1 9>&- || {
    grep -E '(error|warning: unre).*:|BUILD FAILED|FAILED' "$out/build.log" | head -40 >&2 || true
    die "the build failed: $out/build.log"
  }
fi
wait "$boots" || die "not every simulator booted"
boots=""
products=$("${xcode[@]}" -showBuildSettings 2>/dev/null | sed -nE 's/^ +BUILT_PRODUCTS_DIR = (.*)$/\1/p' | head -1)
# The newest, should an older Xcode's be left beside it.
run=$(find "$(dirname "$products")" -maxdepth 1 -name 'iosApp_*.xctestrun' -exec ls -t {} + 2>/dev/null | head -1)
[[ -n $run ]] || die "no test build found: run without --no-build"

echo "ios-test: testing in $shards processes on iOS ${version/-/.} simulators, in the time zone $TEST_RUNNER_TZ ($out/shard-N.log)"
started=$SECONDS
for ((i = 0; i < shards; i++)); do
  rm -rf "$out/shard-$((i + 1)).xcresult"
  # shellcheck disable=SC2086 # one argument per suite: suite names hold no spaces
  xcodebuild test-without-building -xctestrun "$run" -destination "platform=iOS Simulator,id=${simulators[i]}" \
    -resultBundlePath "$out/shard-$((i + 1)).xcresult" ${args[i]} >"$out/shard-$((i + 1)).log" 2>&1 9>&- &
  pids[i]=$!
done

failed=0
total=0
for ((i = 0; i < shards; i++)); do
  status=0
  wait "${pids[i]}" || status=$?
  log=$out/shard-$((i + 1)).log
  # Swift Testing's own count: XCTest's summary beside it always says "Executed 0 tests".
  summary=$(grep -E 'Test run with [0-9]+ tests? in [0-9]+ suites? ' "$log" | tail -1 | sed -E 's/^[^T]*//' || true)
  ran=$(sed -nE 's/^Test run with ([0-9]+) tests?.*/\1/p' <<<"$summary")
  total=$((total + ${ran:-0}))
  if ((status != 0)) || [[ $summary != *" passed "* ]] || ((${ran:-0} == 0)); then
    failed=$((failed + 1))
    echo "ios-test: process $((i + 1)) FAILED (${load[i]} references; ${summary:-no tests ran}): $log" >&2
    grep -E '^✘ .*(recorded an issue|failed after)' "$log" | sed -E 's/^/  /' | cut -c1-300 | head -20 >&2 || true
  else
    echo "ios-test: process $((i + 1)) passed (${load[i]} references; $summary)"
  fi
done
pids=()

elapsed=$((SECONDS - started))
if ((failed > 0)); then
  die "$failed of $shards processes failed ($total tests ran, $((elapsed / 60)) min $((elapsed % 60)) s)"
fi
echo "ios-test: $total tests passed in $shards processes, $((elapsed / 60)) min $((elapsed % 60)) s"
