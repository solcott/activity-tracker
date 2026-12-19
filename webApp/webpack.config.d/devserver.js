// OPFS persistence for the SQLite worker needs cross-origin isolation, and the OAuth loopback
// client requires the app to be served from 127.0.0.1 (not localhost). Device mode's tunnel serves
// it on web-<host> too, rewriting the Host header to this address (scripts/dev.sh), and there the
// app signs in as the AppView's hosted web client instead (auth/web-client).
;(function (config) {
  config.devServer = config.devServer || {}
  config.devServer.host = '127.0.0.1'
  // Read here, when webpack runs, rather than in Gradle at configuration time. The OAuth loopback
  // redirect is derived from the page origin, so any port works; webpack defaults to 8080.
  if (process.env.PORT) config.devServer.port = Number(process.env.PORT)
  // The hot-reload socket follows the page's own address rather than the bind address, so a page
  // opened through the tunnel doesn't reach for the device's own 127.0.0.1 (which phones' browsers
  // ask about as local network access).
  config.devServer.client = Object.assign({}, config.devServer.client, { webSocketURL: 'auto://0.0.0.0:0/ws' })
  config.devServer.historyApiFallback = true
  config.devServer.headers = [
    { key: 'Cross-Origin-Opener-Policy', value: 'same-origin' },
    { key: 'Cross-Origin-Embedder-Policy', value: 'require-corp' },
    // Nothing here is for search engines (feed/signed-out-pages), as the AppView says too.
    { key: 'X-Robots-Tag', value: 'noindex' },
    // A rebuild renames the wasm files webApp.js loads, so nothing may keep an old webApp.js: the tunnel's edge cached it
    // for hours and served one asking for a wasm file the rebuild had removed.
    { key: 'Cache-Control', value: 'no-cache' },
  ]
})(config)
