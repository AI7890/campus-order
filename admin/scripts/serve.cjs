const { spawn } = require('node:child_process')
const child = spawn(process.execPath, [require.resolve('@vue/cli-service/bin/vue-cli-service.js'), 'serve', ...process.argv.slice(2)], { stdio: 'inherit', env: { ...process.env, NODE_OPTIONS: ((process.env.NODE_OPTIONS || '') + ' --openssl-legacy-provider').trim() } })
child.on('exit', code => process.exit(code === null ? 1 : code))
for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => child.kill(signal))
