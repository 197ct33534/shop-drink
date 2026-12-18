import fs from 'node:fs'
import path from 'node:path'
import { spawnSync } from 'node:child_process'
import { fileURLToPath, pathToFileURL } from 'node:url'

const demoDir = path.dirname(fileURLToPath(import.meta.url))
const repoDir = path.dirname(demoDir)
const adminDir = path.join(repoDir, 'yshop-drink-vue3')
const h5Source = path.join(repoDir, 'yshop-drink-uniapp-vue3')
const runDir = path.join(demoDir, '.run')
const h5Output = path.join(runDir, 'h5-dist')
const [mode, ...args] = process.argv.slice(2)

try {
  if (mode === 'build-h5') {
    // Dùng mã nguồn hiện tại và mượn node_modules của bộ UniApp đã cài.
    const [toolchain] = args
    const dependencies = path.join(toolchain, 'node_modules')
    const staged = fs.mkdtempSync(path.join(runDir, 'h5-src-'))
    try {
      for (const entry of fs.readdirSync(h5Source)) {
        if (entry.startsWith('.') || ['node_modules', 'dist', 'unpackage'].includes(entry)) continue
        fs.cpSync(path.join(h5Source, entry), path.join(staged, entry), { recursive: true })
      }
      fs.symlinkSync(dependencies, path.join(staged, 'node_modules'), 'junction')
      // UniApp dò plugin nền tảng qua package.json của dự án đang build.
      const manifestPath = path.join(staged, 'package.json')
      const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
      const toolManifest = JSON.parse(fs.readFileSync(path.join(toolchain, 'package.json'), 'utf8'))
      manifest.dependencies = { ...toolManifest.dependencies, ...manifest.dependencies }
      manifest.devDependencies = { ...toolManifest.devDependencies, ...manifest.devDependencies }
      fs.writeFileSync(manifestPath, JSON.stringify(manifest, null, 2))
      fs.writeFileSync(path.join(staged, 'vite.config.mjs'), [
        "import { defineConfig } from 'vite'",
        "import uniPlugin from '@dcloudio/vite-plugin-uni'",
        'export default defineConfig({ plugins: [(uniPlugin.default || uniPlugin)()] })'
      ].join('\n'))
      const cli = path.join(dependencies, '@dcloudio', 'vite-plugin-uni', 'bin', 'uni.js')
      const result = spawnSync(process.execPath, [cli, 'build', '-p', 'h5'], {
        cwd: staged,
        env: {
          ...process.env,
          NODE_ENV: 'production',
          UNI_INPUT_DIR: staged,
          UNI_OUTPUT_DIR: h5Output
        },
        stdio: 'inherit'
      })
      if (result.error) throw result.error
      if (result.status !== 0 || !fs.existsSync(path.join(h5Output, 'index.html'))) {
        throw new Error('Không tạo được bản H5.')
      }
    } finally {
      fs.rmSync(staged, { recursive: true, force: true })
    }
  } else {
    const viteUrl = pathToFileURL(path.join(adminDir, 'node_modules', 'vite', 'dist', 'node', 'index.js'))
    const { createServer, preview } = await import(viteUrl.href)
    if (mode === 'h5') {
      const [port] = args
      await preview({
        configFile: false,
        root: h5Output,
        base: '/h5/',
        build: { outDir: '.' },
        preview: { host: '127.0.0.1', port: Number(port), strictPort: true }
      })
    } else if (mode === 'admin') {
      const [port, host] = args
      // Giữ cấu hình dev của Admin, bổ sung proxy cùng origin cho toàn bộ API.
      process.env.VITE_BASE_URL = ''
      process.env.VITE_ORDER_CURRENCY = ''
      const backend = process.env.VITE_MALL_H5_API_TARGET
      const cacheDir = path.join(runDir, 'admin-vite-cache')
      const server = await createServer({
        root: adminDir,
        mode: 'dev',
        cacheDir,
        server: {
          host,
          port: Number(port),
          strictPort: true,
          open: false,
          fs: { allow: [adminDir, cacheDir] },
          proxy: {
            '/admin-api/': { target: backend, changeOrigin: true },
            '/app-api/': { target: backend, changeOrigin: true },
            '/h5/': { target: process.env.VITE_MALL_H5_PROXY_TARGET, changeOrigin: true }
          }
        }
      })
      await server.listen()
      server.printUrls()
    } else {
      throw new Error('Lệnh frontend demo không hợp lệ.')
    }
  }
} catch (error) {
  console.error('Không chạy được frontend demo.', error)
  process.exit(1)
}
