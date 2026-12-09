// Built-in replacements for glob 7's tiny helper deps (fs.realpath, path-is-absolute,
// inflight, once, inherits), so the vendored copy needs only minimatch.
'use strict'
var fs = require('fs')
var path = require('path')
var util = require('util')

exports.rp = {
  realpath: function (p, cache, cb) { return fs.realpath(p, cb) },
  realpathSync: function (p) { return fs.realpathSync(p) }
}
exports.isAbsolute = path.isAbsolute
exports.inherits = util.inherits

exports.once = function once (fn) {
  var called = false, value
  return function () {
    if (called) return value
    called = true
    value = fn.apply(this, arguments)
    return value
  }
}

// inflight: dedupe concurrent callbacks for the same key (without the original's leak).
var reqs = Object.create(null)
exports.inflight = function inflight (key, cb) {
  if (reqs[key]) { reqs[key].push(cb); return null }
  reqs[key] = [cb]
  return function () {
    var cbs = reqs[key]
    delete reqs[key]
    var args = arguments, self = this
    for (var i = 0; i < cbs.length; i++) cbs[i].apply(self, args)
  }
}
