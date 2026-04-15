const { spawnSync } = require('node:child_process')
const path = require('node:path')
const release = process.argv.includes('--release')
if (release) {
  const errors = require('./release-config.cjs').validateReleaseConfig(process.env)
  if (errors.length) { console.error(errors.join('\n')); process.exit(1) }
}
const root = path.resolve(__dirname, '..')
const env = { ...process.env, NODE_ENV: 'production', UNI_PLATFORM: 'mp-weixin', UNI_CLI_CONTEXT: root, UNI_SASS_IMPLEMENTATION_NAME: 'dart-sass', UNI_INPUT_DIR: root, UNI_OUTPUT_DIR: path.join(root, 'unpackage/dist/build/mp-weixin'), NODE_OPTIONS: ((process.env.NODE_OPTIONS || '') + ' --openssl-legacy-provider').trim() }
const result = spawnSync(process.execPath, ['--require', path.join(__dirname, 'legacy-build-compat.cjs'), require.resolve('@vue/cli-service/bin/vue-cli-service.js'), 'uni-build'], { cwd: root, env, stdio: 'inherit' })
if (result.error) console.error(result.error.message)
const fs = require('node:fs')
const artifact = path.join(env.UNI_OUTPUT_DIR, 'app.json')
if (result.status === 0 && !fs.existsSync(artifact)) { console.error('编译器未生成 app.json'); process.exit(1) }
if (result.status === 0) {
  const projectPath = path.join(env.UNI_OUTPUT_DIR, 'project.config.json')
  const project = JSON.parse(fs.readFileSync(projectPath, 'utf8'))
  // 编译产物本身即小程序根目录，不能继承源码目录的入口路径。
  project.miniprogramRoot = "./"
  if (process.env.WECHAT_APP_ID) project.appid = process.env.WECHAT_APP_ID
  if (release) {
    project.appid = process.env.WECHAT_APP_ID
    project.setting = {...project.setting, urlCheck: true, uploadWithSourceMap: false}
  }
  fs.writeFileSync(projectPath, JSON.stringify(project, null, 2))
}
process.exit(result.status === null ? 1 : result.status)
