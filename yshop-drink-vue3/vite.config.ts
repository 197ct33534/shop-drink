import { resolve } from 'path'
import { loadEnv } from 'vite'
import type { UserConfig, ConfigEnv } from 'vite'
import { createVitePlugins } from './build/vite'
import { include, exclude } from "./build/vite/optimize"
// 当前执行node命令时文件夹的地址(工作目录)
const root = process.cwd()

// 路径查找
function pathResolve(dir: string) {
  return resolve(root, '.', dir)
}

// https://vitejs.dev/config/
export default ({ command, mode }: ConfigEnv): UserConfig => {
  const env = loadEnv(mode, root)
  const assetProxy = /^https?:\/\//i.test(env.VITE_BASE_URL)
    ? { '/admin-api/infra/file/': { target: env.VITE_BASE_URL, changeOrigin: true } }
    : undefined
  const h5Proxy = env.VITE_MALL_H5_PROXY_TARGET
    ? {
        '/h5/': { target: env.VITE_MALL_H5_PROXY_TARGET, changeOrigin: true },
        '/app-api/': { target: env.VITE_MALL_H5_API_TARGET || env.VITE_BASE_URL, changeOrigin: true }
      }
    : undefined
  const proxy = { ...assetProxy, ...h5Proxy }
  const modernBuild = command === 'build' && env.VITE_BUILD_MODERN === 'true'
  const dropDebugger = env.VITE_DROP_DEBUGGER === 'true'
  const dropConsole = env.VITE_DROP_CONSOLE === 'true'
  const esbuildDrop: ('debugger' | 'console')[] = []
  if (dropDebugger) esbuildDrop.push('debugger')
  if (dropConsole) esbuildDrop.push('console')
  return {
    base: env.VITE_BASE_PATH,
    root: root,
    // 服务端渲染
    server: {
      port: Number(env.VITE_PORT), // 端口号
      host: "0.0.0.0",
      open: env.VITE_OPEN === 'true',
      proxy
    },
    preview: { proxy },
    // 项目使用的vite插件。 单独提取到build/vite/plugin中管理
    plugins: createVitePlugins(!modernBuild),
    esbuild: modernBuild ? { drop: esbuildDrop } : undefined,
    css: {
      preprocessorOptions: {
        scss: {
          additionalData: '@import "./src/styles/variables.scss";',
          javascriptEnabled: true
        }
      }
    },
    resolve: {
      extensions: ['.mjs', '.js', '.ts', '.jsx', '.tsx', '.json', '.scss', '.css'],
      alias: [
        {
          find: 'vue-i18n',
          replacement: 'vue-i18n/dist/vue-i18n.cjs.js'
        },
        {
          find: /\@\//,
          replacement: `${pathResolve('src')}/`
        }
      ]
    },
    build: {
      target: modernBuild ? 'esnext' : undefined,
      minify: modernBuild ? 'esbuild' : 'terser',
      outDir: env.VITE_OUT_DIR || 'dist',
      sourcemap: env.VITE_SOURCEMAP === 'true' ? 'inline' : false,
      // brotliSize: false,
      terserOptions: {
        compress: {
          drop_debugger: dropDebugger,
          drop_console: dropConsole
        }
      }
    },
    optimizeDeps: { include, exclude }
  }
}
