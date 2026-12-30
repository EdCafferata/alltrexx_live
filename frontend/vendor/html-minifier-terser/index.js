// html-webpack-plugin (via react-scripts) roept alleen minify(html, opties) aan, bij de productiebouw van
// public/index.html. Dat bestand is klein; ongewijzigd teruggeven scheelt niets en haalt de kwetsbare code weg.
exports.minify = (html) => html;
