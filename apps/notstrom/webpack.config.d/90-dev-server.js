// Notstrom's dev server: a port of its own, beside the viz demo's (18751), no browser opened by itself, and the page
// for every path that is no file.
if (config.devServer) {
    config.devServer.port = 18752
    config.devServer.open = false
    config.devServer.hot = false
    config.devServer.client = { logging: 'none' }
    // Every path that is no file gets the page: the app routes by path (/dev/hands, Nav)
    config.devServer.historyApiFallback = true
}
