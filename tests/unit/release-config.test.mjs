// Cấu hình mặc định của bản phát hành: không mã OTP cố định, không địa chỉ máy lập trình, không máy chủ của bên khác.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'

const read = path => readFileSync(new URL('../../' + path, import.meta.url), 'utf8')

test('Mã OTP mặc định là số ngẫu nhiên 6 chữ số', () => {
  const yaml = read('yshop-drink-boot3/yshop-server/src/main/resources/application.yaml')
  const [begin, end] = ['begin', 'end'].map(key => Number(yaml.match(new RegExp(`^\\s*${key}-code:\\s*(\\d+)`, 'm'))[1]))
  assert.deepEqual([begin, end], [100000, 999999])
})

test('Bộ cài quán mới chạy đủ các migration POS theo thứ tự', () => {
  const files = readdirSync(new URL('../../yshop-drink-boot3/sql', import.meta.url)).filter(name => /^pos-\d+/.test(name)).sort()
  assert.deepEqual(read('yshop-drink-boot3/script/install/install-new-shop.ps1').match(/pos-\d+[\w-]*\.sql/g), files)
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

test('Hồ sơ prod tắt tài liệu API, Druid và các endpoint giám sát', () => {
  const yaml = read('yshop-drink-boot3/yshop-server/src/main/resources/application-prod.yaml').replace(/\r/g, '')
  assert.match(yaml, /api-docs:\n    enabled: false/)
  assert.match(yaml, /swagger-ui:\n    enabled: false/)
  assert.match(yaml, /stat-view-servlet:\n        enabled: false/)
  assert.match(yaml, /include: health\n/)
  assert.match(yaml, /captcha:\n    enable: true/)
  assert.doesNotMatch(yaml, /PASSWORD:[^}\s]/, 'mật khẩu không được có giá trị dự phòng')
})

test('Bản khách và Admin mặc định tắt tính năng mô phỏng và luồng thành viên', () => {
  const guest = read('yshop-drink-uniapp-vue3/.env.example')
  for (const flag of ['GUEST_VIETQR', 'GUEST_DELIVERY', 'MEMBER_APP']) assert.match(guest, new RegExp(`VITE_${flag}_ENABLED=false`))
  const admin = read('yshop-drink-vue3/.env.prod')
  for (const flag of ['GUEST_VIETQR', 'GUEST_DELIVERY']) assert.match(admin, new RegExp(`VITE_${flag}_ENABLED=false`))
  assert.match(admin, /VITE_GUEST_PRINT_QUEUE_ENABLED=true/)
})

test('Bản giao khách không còn máy chủ và khóa của hãng gốc', () => {
  for (const path of ['yshop-drink-uniapp-vue3/manifest.json', 'yshop-drink-uniapp-vue3/config/index.js',
    'yshop-drink-vue3/index.html', 'yshop-drink-vue3/package.json', 'yshop-drink-vue3/src/config/axios/service.ts',
    'yshop-drink-vue3/src/layout/components/UserInfo/src/UserInfo.vue']) {
    assert.doesNotMatch(read(path), /yixiang\.co|gitee\.com|OGABZ|wx[0-9a-f]{16}|logo\.gif/, path)
  }
})
