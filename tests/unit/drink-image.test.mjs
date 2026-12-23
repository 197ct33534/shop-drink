import test from 'node:test'
import assert from 'node:assert/strict'
import { drinkImageUrl, lineImage } from '../../yshop-drink-uniapp-vue3/utils/drinkImage.mjs'

test('Ảnh món dùng gốc API và bỏ qua ảnh giữ chỗ', () => {
  const path = '/admin-api/infra/file/4/get/tea.jpg'
  const api = 'https://api.example/app-api'
  assert.equal(drinkImageUrl(path, api), 'https://api.example' + path)
  assert.equal(drinkImageUrl(path, '/app-api'), path)
  assert.equal(drinkImageUrl('https://cdn.example/a.jpg', api), 'https://cdn.example/a.jpg')
  assert.equal(drinkImageUrl('/fixture-vn-catalog-placeholder.png?v=1'), '')
  assert.equal(drinkImageUrl('  '), '')
})

test('Chỉ tra theo tên khi dòng đơn thiếu mã món', () => {
  const menu = [{ id: 1, storeName: 'Trà vải', image: 'vai.jpg' }]
  assert.equal(lineImage(menu, { productId: '1' }), 'vai.jpg')
  assert.equal(lineImage(menu, { name: 'Trà vải' }), 'vai.jpg')
  assert.equal(lineImage(menu, { productId: 2, name: 'Trà vải' }), '')
})
