// Starts the app once the browser is known to let it keep its data, and says so rather than spinning for ever when it can't start.
(function () {
    function say(text) {
        var loading = document.getElementById("loading");
        // Gone once the app draws: what goes wrong from then on is the app's to say.
        if (!loading) return;
        var message = document.createElement("div");
        message.className = "failed";
        message.setAttribute("role", "alert");
        message.appendChild(document.createElement("p")).textContent = text;
        loading.replaceWith(message);
    }
    // The usual cause is a browser too old for WebAssembly GC, which the app is built on.
    function failed() {
        say("Activity Tracker couldn't start in this browser. It needs a recent Chrome, Edge, Firefox or Safari (18.2 or later). " +
            "Update your browser, then reload the page.");
    }
    function start() {
        var app = document.createElement("script");
        // Absolute, so a link's nested path (/profile/…/activity/…) loads the same script (ui/web-history).
        app.src = "/webApp.js";
        app.onerror = failed;
        document.body.appendChild(app);
    }
    window.addEventListener("error", failed);
    window.addEventListener("unhandledrejection", failed);
    if (typeof WebAssembly !== "object" || !navigator.storage || !navigator.storage.getDirectory) return failed();
    // The app's database is in the browser's private file system, which Safari and Firefox refuse in private windows. Without it the app
    // would wait for its first answer for good.
    navigator.storage.getDirectory().then(start, function () {
        say("Your browser isn't letting Activity Tracker keep data here, which it needs to run. This happens in private windows. " +
            "Open this page in a regular window instead.");
    });
})();
