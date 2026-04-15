// The upstream Vue 2/PostCSS build chain still calls utilities removed in Node 24.
// Scope compatibility to the compiler subprocess; application code is unaffected.
const util = require('node:util')
if (!util.isRegExp) util.isRegExp = util.types.isRegExp
if (!util.isDate) util.isDate = util.types.isDate
if (!util.isArray) util.isArray = Array.isArray
