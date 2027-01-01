// If the app fails before it draws (the spinner still up), say so rather than spinning for ever. The usual cause is a browser too old
// for WebAssembly GC, which the app is built on.
(function () {
    function failed() {
        var loading = document.getElementById("loading");
        if (!loading) return;
        loading.outerHTML = '<div class="failed" role="alert"><p>Activity Tracker couldn\'t start in this browser. ' +
            'It needs a recent Chrome, Edge, Firefox or Safari (18.2 or later). Update your browser, then reload the page.</p></div>';
    }
    window.addEventListener("error", failed);
    window.addEventListener("unhandledrejection", failed);
    if (typeof WebAssembly !== "object") window.addEventListener("DOMContentLoaded", failed);
})();
