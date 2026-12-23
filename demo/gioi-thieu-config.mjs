// Tạo cấu hình cho trang giới thiệu: liên kết dùng thử, mã QR và số liên hệ.
import fs from 'node:fs'
import path from 'node:path'
import { createRequire } from 'node:module'
import { fileURLToPath } from 'node:url'

const adminDir = path.join(path.dirname(fileURLToPath(import.meta.url)), '..', 'yshop-drink-vue3')
const QRCode = createRequire(path.join(adminDir, 'package.json'))('qrcode')
const { INTRO_TABLE_TOKEN = '', INTRO_H5_BASE = '', SALES_NAME = '', SALES_PHONE = '', SALES_EMAIL = '', SALES_ADDRESS = '',
  SALES_BUSINESS = '', SALES_AREA = '', SALES_HOURS = '', SALES_DATA_POLICY = '' } = process.env
const config = { name: SALES_NAME.trim(), phone: SALES_PHONE.replace(/\D/g, ''), email: SALES_EMAIL.trim(), address: SALES_ADDRESS.trim(),
  business: SALES_BUSINESS.trim(), area: SALES_AREA.trim(), hours: SALES_HOURS.trim(), dataPolicy: SALES_DATA_POLICY.trim() }
if (/^[\w-]{43}$/.test(INTRO_TABLE_TOKEN)) {
  const menu = `#/pages/table-menu/table-menu?token=${INTRO_TABLE_TOKEN}`
  config.tryUrl = `/h5/${menu}`
  // Địa chỉ 127.0.0.1 không mở được trên điện thoại nên không hiện mã.
  if (INTRO_H5_BASE && !INTRO_H5_BASE.includes('127.0.0.1')) {
    config.qrSvg = await QRCode.toString(INTRO_H5_BASE + menu, { type: 'svg', margin: 0 })
  }
}
const file = path.join(adminDir, 'public', 'gioi-thieu', 'config.js')
fs.writeFileSync(file, `window.SHOP_DRINK_INTRO = ${JSON.stringify(config).replace(/</g, '\\u003c')}\n`)
