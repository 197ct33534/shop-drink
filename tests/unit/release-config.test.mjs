// Cấu hình mặc định của bản phát hành: không mã OTP cố định, không địa chỉ máy lập trình, không máy chủ của bên khác.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const read = path => readFileSync(new URL('../../' + path, import.meta.url), 'utf8')

test('Mã OTP mặc định là số ngẫu nhiên 6 chữ số', () => {
  const yaml = read('yshop-drink-boot3/yshop-server/src/main/resources/application.yaml')
  const [begin, end] = ['begin', 'end'].map(key => Number(yaml.match(new RegExp(`^\\s*${key}-code:\\s*(\\d+)`, 'm'))[1]))
  assert.deepEqual([begin, end], [100000, 999999])
})

test('Bản Admin production gọi API cùng tên miền', () => {
  assert.doesNotMatch(read('yshop-drink-vue3/.env.prod'), /localhost|127\.0\.0\.1/)
})

test('App khách không có sẵn địa chỉ máy chủ của bên khác', () => {
  assert.doesNotMatch(read('yshop-drink-uniapp-vue3/config/index.js'), /_API_URL = 'https/)
})

test('Ảnh tải lên trong dữ liệu gốc dùng đường dẫn tương đối', () => {
  assert.doesNotMatch(read('yshop-drink-boot3/sql/yixiang-drink-open.sql'), /DBFileClientConfig\\",\\"domain\\":\\"http:\/\/localhost/)
})
