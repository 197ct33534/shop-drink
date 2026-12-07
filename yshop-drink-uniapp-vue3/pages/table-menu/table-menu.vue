<template>
  <view class="table-menu">
    <view v-if="loading" class="message">Đang tải thực đơn…</view>
    <view v-else-if="error" class="message">
      <text>{{ error }}</text>
      <button v-if="canRetry" class="retry" size="mini" @tap="loadMenu">Thử lại</button>
    </view>
    <template v-if="!loading">
      <view v-if="!error" class="menu-header">
        <text class="branch">{{ shop.name }}</text>
        <text v-if="deliveryShopId" class="table">Giao hàng mô phỏng</text>
        <text v-else class="table">Bàn {{ table }}</text>
        <text v-if="!canSubmitOrder" class="help">Vui lòng gọi nhân viên để đặt món{{ shop.currency === 'VND' ? '' : ' và hỏi giá' }}.</text>
      </view>
      <view v-if="savedReceipts.length || (!error && (pendingOrder || orderError))" class="category" aria-live="polite">
        <text class="category-name">Đơn của bạn</text>
        <template v-if="!error && pendingOrder">
          <text class="help">Đang chờ xác nhận đơn trước. Thử lại yêu cầu này để tránh gửi trùng.</text>
          <button v-if="canSubmitOrder" class="choice selected" size="mini" :disabled="sendingOrder" @tap="submitOrder">
            {{ sendingOrder ? 'Đang gửi đơn…' : 'Thử lại đơn đang chờ' }}
          </button>
        </template>
        <text v-if="!error && orderError" class="description" role="alert">{{ orderError }}</text>
        <view v-for="entry in savedReceipts" :key="entry.orderId" class="menu-item">
          <button class="choice" size="mini" :disabled="receiptLoading" @tap="loadReceipt(entry)">
            Xem đơn #{{ entry.numberId }}
          </button>
        </view>
        <view v-if="receipt" class="product-options">
          <text class="item-name">Đơn #{{ receipt.numberId }}</text>
          <template v-if="deliveryShopId">
            <text class="table">{{ receipt.address }}</text>
            <text class="description">Phí giao hàng {{ formatVndPrice(receipt.deliveryFee) }}</text>
            <text class="description">Khoảng cách giao {{ receipt.distanceMeters }} m</text>
            <text v-if="receipt.canPay" class="description">Có thể thanh toán tiền mặt khi nhận hàng.</text>
          </template>
          <text v-else class="table">Bàn {{ receipt.tableLabel }}</text>
          <template v-if="receipt.discount">
            <text class="description">Tiền món {{ formatVndPrice(receipt.subtotal) }}</text>
            <text class="description">Giảm giá −{{ formatVndPrice(receipt.discount) }}</text>
          </template>
          <text class="item-price">Tổng tiền {{ formatVndPrice(receipt.total) }}</text>
          <text class="description">{{ receipt.preparation }}</text>
          <text class="description">{{ receipt.payment }}</text>
          <template v-if="!error && vietQrEnabled && receipt.canPay && vndAmount(receipt.total) > 0">
            <button v-if="!vietQr" class="choice" size="mini" :disabled="vietQrLoading" @tap="loadVietQr">
              {{ vietQrLoading ? 'Đang lấy mã…' : 'Thanh toán VietQR' }}
            </button>
            <view v-else class="product-options">
              <text v-if="vietQr.simulated" class="description">Mô phỏng VietQR. Không dùng để chuyển tiền.</text>
              <text v-else class="description">Đang chờ xác nhận chuyển khoản.</text>
              <text class="item-price">{{ formatVndPrice(vietQr.amount) }}</text>
              <text class="description">Mã tham chiếu {{ vietQr.reference }}</text>
              <image v-if="vietQr.image" class="vietqr-image" :src="vietQr.image" alt="Mã VietQR của đơn hàng" />
              <!-- #ifdef H5 -->
              <a v-if="vietQr.checkoutUrl" :href="vietQr.checkoutUrl" target="_blank" rel="noopener noreferrer">Mở trang thanh toán payOS</a>
              <!-- #endif -->
              <button class="choice" size="mini" @tap="loadReceipt(receiptEntry)">Làm mới trạng thái đơn</button>
            </view>
            <text v-if="vietQrError" class="description" role="alert">{{ vietQrError }}</text>
          </template>
        </view>
        <text v-if="receiptError" class="description" role="alert">{{ receiptError }}</text>
      </view>
      <view v-if="!error && categories.length === 0" class="message">Chi nhánh chưa có món trong thực đơn.</view>
      <view v-for="category in error ? [] : categories" :key="category.id" class="category">
        <text class="category-name">{{ category.name }}</text>
        <view v-for="item in category.goodsList" :key="item.id" class="menu-item">
          <text class="item-name">{{ item.storeName }}</text>
          <text v-if="item.displayPrice" class="item-price">{{ item.displayPrice }}</text>
          <text v-if="item.storeInfo" class="description">{{ item.storeInfo }}</text>
          <button class="choice" size="mini" :disabled="!!pendingOrder" @tap="openProduct(item.id)">Chọn món</button>
          <view v-if="activeId === item.id" class="product-options">
            <text v-if="productLoading">Đang tải tùy chọn…</text>
            <view v-else-if="productError">
              <text>{{ productError }}</text>
              <button class="choice" size="mini" @tap="openProduct(item.id)">Thử lại</button>
            </view>
            <template v-else-if="product">
              <view v-for="(group, index) in groups" :key="group.id" class="option-group">
                <text>{{ group.label }}</text>
                <view class="option-buttons">
                  <button v-for="value in group.values" :key="value" class="choice" size="mini"
                    :class="{ selected: selections[index] === value }"
                    :aria-pressed="selections[index] === value"
                    @tap="selectOption(index, value)">{{ value }}</button>
                </view>
              </view>
              <text v-if="!allSelected">Chọn đủ tùy chọn để xem giá và số lượng.</text>
              <text v-else-if="!remaining">Tổ hợp này hết hàng hoặc đã đạt số lượng có sẵn.</text>
              <template v-else>
                <text v-if="selectedTotal" class="item-price">{{ selectedTotal }}</text>
                <view class="option-buttons">
                  <button class="choice" size="mini" :disabled="quantity <= 1" aria-label="Giảm số lượng" @tap="quantity--">−</button>
                  <text class="quantity">{{ quantity }}</text>
                  <button class="choice" size="mini" :disabled="quantity >= remaining" aria-label="Tăng số lượng" @tap="quantity++">+</button>
                </view>
                <button class="choice selected" size="mini" @tap="addSelection">Thêm vào danh sách</button>
              </template>
              <button class="choice" size="mini" @tap="closeProduct">Đóng tùy chọn</button>
            </template>
          </view>
        </view>
      </view>
      <view v-if="!error && draft.length" class="category">
        <text class="category-name">Món đã chọn</text>
        <view v-for="line in draft" :key="line.key" class="menu-item">
          <text class="item-name">{{ line.name }} × {{ line.quantity }}</text>
          <text v-if="line.options.length" class="description">{{ line.options.join(' · ') }}</text>
          <text v-if="line.price != null" class="item-price">{{ formatVndPrice(line.price * line.quantity) }}</text>
          <view v-if="!deliveryShopId && canSubmitOrder" class="product-options">
            <text class="description">Ghi chú cho dòng món (không bắt buộc)</text>
            <input v-model="line.note" class="note-input" :aria-label="'Ghi chú cho ' + line.name"
              placeholder="Nhập ghi chú cho món" :maxlength="maxNoteLength" :disabled="!!pendingOrder"
              @update:model-value="clearQuote" />
          </view>
          <button class="choice" size="mini" :disabled="!!pendingOrder" @tap="removeLine(line.key)">Bỏ món</button>
        </view>
        <template v-if="shop.currency === 'VND'">
          <view v-if="deliveryShopId" class="option-buttons">
            <button v-for="destination in deliveryDestinations" :key="destination.id" class="choice" size="mini"
              :class="{ selected: destinationId === destination.id }" :aria-pressed="destinationId === destination.id"
              :disabled="!!pendingOrder" @tap="selectDestination(destination.id)">{{ destination.label }}</button>
          </view>
          <view v-if="voucherEnabled && !deliveryShopId && canSubmitOrder" class="product-options">
            <text class="description">Mã giảm giá (không bắt buộc)</text>
            <input class="voucher-input" aria-label="Mã giảm giá" placeholder="Nhập mã giảm giá"
              v-model="voucherCode" :disabled="!!pendingOrder" maxlength="32" />
          </view>
          <button class="choice selected" size="mini" :disabled="quotePending || !!pendingOrder || (deliveryShopId && !destinationId)" @tap="loadQuote">
            {{ quotePending ? 'Đang lấy báo giá…' : 'Xem báo giá' }}
          </button>
          <text v-if="quoteError" class="description" role="alert">{{ quoteError }}</text>
          <view v-if="quote" class="product-options" aria-live="polite">
            <text class="item-name">{{ deliveryShopId ? 'Tạm tính theo món và phí giao mô phỏng' : 'Báo giá từ hệ thống' }}</text>
            <text v-if="deliveryShopId" class="description">{{ quote.distanceMeters }} m · Phí giao {{ formatVndPrice(quote.deliveryFee) }}</text>
            <view v-for="line in quote.items" :key="line.key" class="menu-item">
              <text>{{ line.name }} × {{ line.quantity }}</text>
              <text v-if="line.note" class="description">Ghi chú: {{ line.note }}</text>
              <text class="item-price">{{ formatVndPrice(line.lineTotal) }}</text>
            </view>
            <template v-if="quote.discount">
              <text class="description">Tiền món {{ formatVndPrice(quote.subtotal) }}</text>
              <text class="description">Giảm giá −{{ formatVndPrice(quote.discount) }}</text>
            </template>
            <text class="item-name">Tổng báo giá {{ formatVndPrice(quote.total) }}</text>
            <button v-if="canSubmitOrder && !pendingOrder" class="choice selected" size="mini" @tap="submitOrder">
              Gửi đơn
            </button>
            <text v-else-if="!canSubmitOrder" class="help">Chưa gửi đơn. Vui lòng gọi nhân viên để đặt món.</text>
          </view>
        </template>
      </view>
    </template>
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { createGuestDelivery, createGuestDeliveryVietQr, createTableOrder, createTableOrderVietQr, getGuestDeliveryReceipt, getShop, getTableMenuProduct, getTableOrderReceipt, menuGoods, quoteGuestDelivery, quoteTableMenu, resolveTable } from '@/api/goods'
import { reconcileQuote, vndAmount } from './quote.mjs'
import { getOptionGroups, resolveSelection } from './sku.mjs'
import { compactReceiptLinks, compactReceipts, guestOrderingEnabled, hasReceiptIdentity, newOrderRequestId, parseReceipt, qrReceiptDigest } from './receipt.mjs'

const publicRequest = { login: false, silent: true }
const receiptLinksKey = 'yshop:guest-order-links'
const maxNoteLength = 120
const deliveryEnabled = import.meta.env.VITE_GUEST_DELIVERY_ENABLED === 'true'
const deliveryShopId = ref(null)
const destinationId = ref('')
const deliveryDestinations = [
  { id: 'vn-pilot-in-range', label: 'Trong vùng giao' },
  { id: 'vn-pilot-boundary', label: 'Tại giới hạn giao' },
  { id: 'vn-pilot-outside', label: 'Ngoài vùng giao' },
  { id: 'vn-pilot-unavailable', label: 'Tuyến chưa có dữ liệu' },
]
const vndFormatter = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const shop = ref(null)
const table = ref('')
const categories = ref([])
const loading = ref(true)
const error = ref('')
const canRetry = ref(false)
const activeId = ref(null)
const product = ref(null)
const productLoading = ref(false)
const productError = ref('')
const selections = ref([])
const quantity = ref(1)
const draft = ref([])
const quote = ref(null)
const quotePending = ref(false)
const quoteError = ref('')
const voucherEnabled = import.meta.env.VITE_GUEST_TABLE_VOUCHER_ENABLED === 'true'
const voucherCode = ref('')
const pendingOrder = ref(null)
const savedReceipts = ref([])
const sendingOrder = ref(false)
const receipt = ref(null)
const receiptEntry = ref(null)
const receiptLoading = ref(false)
const vietQrEnabled = import.meta.env.VITE_GUEST_VIETQR_ENABLED === 'true'
const vietQr = ref(null)
const vietQrLoading = ref(false)
const vietQrError = ref('')
const orderError = ref('')
const receiptError = ref('')
const canSubmitOrder = computed(() => guestOrderingEnabled && !error.value && shop.value?.currency === 'VND')
const groups = computed(() => product.value ? getOptionGroups(product.value) : [])
const allSelected = computed(() => selections.value.length === groups.value.length && selections.value.every(Boolean))
const selection = computed(() => product.value ? resolveSelection(product.value, groups.value, selections.value) : null)
const selectionKey = computed(() => selection.value ? JSON.stringify([activeId.value, selection.value.sku ?? '']) : '')
const remaining = computed(() => {
  const stock = Number(selection.value?.stock)
  if (!Number.isSafeInteger(stock) || stock <= 0) return 0
  const inDraft = draft.value.find(line => line.key === selectionKey.value)?.quantity ?? 0
  return Math.max(0, stock - inDraft)
})
const selectedPrice = computed(() => shop.value?.currency === 'VND' ? vndAmount(selection.value?.price) : null)
const selectedTotal = computed(() => selectedPrice.value == null ? '' : formatVndPrice(selectedPrice.value * quantity.value))
let productRequest = 0
let quoteRequest = 0
let confirmedTable
let token
let receiptDigest

onLoad((query) => {
  const qrToken = query?.token
  if (deliveryEnabled && !qrToken && typeof query?.deliveryShopId === 'string' &&
      /^[1-9][0-9]{0,9}$/.test(query.deliveryShopId) && Number(query.deliveryShopId) <= 2147483647) {
    deliveryShopId.value = Number(query.deliveryShopId)
    loadMenu()
    return
  }
  if (typeof qrToken !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(qrToken)) {
    error.value = 'Mã QR không hợp lệ. Vui lòng quét lại mã trên bàn.'
    loading.value = false
    return
  }

  token = qrToken
  receiptDigest = qrReceiptDigest(token).catch(() => null)
  loadMenu()
})

function formatVndPrice(value) {
  const amount = vndAmount(value)
  return amount == null ? '' : vndFormatter.format(amount)
}

async function openProduct(id) {
  const request = ++productRequest
  activeId.value = id
  product.value = null
  productError.value = ''
  productLoading.value = true
  try {
    const detail = await getTableMenuProduct(id, publicRequest)
    if (request !== productRequest) return
    if (Number(detail?.id) !== Number(id)) throw new Error('Invalid product response')
    product.value = detail
    selections.value = groups.value.map(() => '')
    quantity.value = 1
  } catch {
    if (request === productRequest) productError.value = 'Không tải được tùy chọn của món.'
  } finally {
    if (request === productRequest) productLoading.value = false
  }
}

function closeProduct() {
  ++productRequest
  activeId.value = null
}

function selectOption(index, value) {
  selections.value[index] = value
  quantity.value = 1
}

function addSelection() {
  if (pendingOrder.value || !selection.value || quantity.value < 1 || quantity.value > remaining.value) return
  clearQuote()
  const existing = draft.value.find(line => line.key === selectionKey.value)
  if (existing) existing.quantity += quantity.value
  else {
    draft.value.push({
      key: selectionKey.value,
      productId: activeId.value,
      sku: selection.value.sku,
      name: product.value.storeName,
      options: groups.value.map((group, index) => group.label + ': ' + selections.value[index]),
      price: selectedPrice.value,
      quantity: quantity.value,
      note: '',
    })
  }
  closeProduct()
}

function removeLine(key) {
  if (pendingOrder.value) return
  clearQuote()
  draft.value = draft.value.filter(line => line.key !== key)
}

function clearQuote() {
  ++quoteRequest
  quote.value = null
  quoteError.value = ''
  quotePending.value = false
}

function selectDestination(id) {
  if (pendingOrder.value) return
  destinationId.value = id
  clearQuote()
}

watch(voucherCode, clearQuote, { flush: 'sync' })

function draftOrderItems() {
  return draft.value.map(({ productId, sku, quantity, note }) => {
    const text = !deliveryShopId.value ? note.trim() : ''
    return { productId, sku: sku ?? '', quantity, ...(text ? { note: text } : {}) }
  })
}

async function loadQuote() {
  if (quotePending.value || pendingOrder.value || (!deliveryShopId.value && !confirmedTable?.id) || shop.value?.currency !== 'VND' || !draft.value.length) return
  clearQuote()
  const request = quoteRequest
  const items = draftOrderItems()
  if (items.some(({ note }) => note && (note.length > maxNoteLength || /[\x00-\x1f\x7f-\x9f]/.test(note)))) {
    quoteError.value = 'Ghi chú chỉ dùng văn bản một dòng, tối đa 120 ký tự.'
    return
  }
  const code = voucherEnabled && !deliveryShopId.value && canSubmitOrder.value
    ? voucherCode.value.trim().toUpperCase() : ''
  if (code && !/^[A-Z0-9][A-Z0-9_-]{0,31}$/.test(code)) {
    quoteError.value = 'Mã giảm giá chỉ dùng chữ cái, số, dấu gạch ngang hoặc gạch dưới.'
    return
  }
  quotePending.value = true
  try {
    if (deliveryShopId.value) {
      const destination = destinationId.value
      const result = await quoteGuestDelivery({ shopId: deliveryShopId.value, destinationId: destination }, publicRequest)
      if (request !== quoteRequest) return
      const deliveryFee = vndAmount(result?.deliveryFee)
      const minimum = vndAmount(result?.minimumOrderAmount)
      const subtotal = vndAmount(draft.value.reduce((total, line) => total + line.price * line.quantity, 0))
      if (result?.simulated !== true || result.currency !== 'VND' || Number(result.shopId) !== deliveryShopId.value ||
          result.destinationId !== destination || !Number.isSafeInteger(result.distanceMeters) ||
          result.distanceMeters < 0 || deliveryFee == null || minimum == null || subtotal == null ||
          draft.value.some(line => line.price == null) || vndAmount(subtotal + deliveryFee) == null) {
        throw new Error('Invalid delivery quote')
      }
      if (subtotal < minimum) {
        quoteError.value = 'Đơn giao hàng tối thiểu ' + formatVndPrice(minimum) + '.'
        return
      }
      quote.value = {
        items: draft.value.map(line => ({ ...line, lineTotal: line.price * line.quantity })),
        total: subtotal + deliveryFee,
        deliveryFee,
        distanceMeters: result.distanceMeters,
      }
      return
    }
    const result = await quoteTableMenu({ token, items, ...(code ? { voucherCode: code } : {}) }, publicRequest)
    if (request !== quoteRequest) return
    const confirmed = reconcileQuote(result, confirmedTable, items, Boolean(code))
    if (!confirmed) throw new Error('Invalid quote response')
    quote.value = { ...confirmed, ...(code ? { voucherCode: code } : {}) }
  } catch (failure) {
    if (request === quoteRequest) {
      const code = Number(failure?.data?.code ?? failure?.status)
      if (deliveryShopId.value) {
        quoteError.value = code === 409 ? 'Điểm giao nằm ngoài vùng phục vụ.' : 'Không lấy được phí giao hàng. Vui lòng thử lại.'
        return
      }
      quoteError.value = code === 404
        ? 'Mã QR này không còn dùng được. Vui lòng hỏi nhân viên.'
        : code === 400 && voucherCode.value.trim()
          ? 'Mã giảm giá chưa áp dụng được. Hãy kiểm tra mã hoặc giá trị đơn.'
          : 'Không lấy được báo giá. Vui lòng kiểm tra lại món hoặc hỏi nhân viên.'
    }
  } finally {
    if (request === quoteRequest) quotePending.value = false
  }
}

function orderStorageKey() {
  return deliveryShopId.value
    ? 'yshop:guest-delivery:' + deliveryShopId.value
    : 'yshop:guest-orders:' + confirmedTable.shopId + ':' + confirmedTable.id
}

function storeOrders(nextPending, nextReceipts) {
  const key = orderStorageKey()
  uni.setStorageSync(key, { pending: nextPending, receipts: nextReceipts })
  pendingOrder.value = nextPending
  savedReceipts.value = nextReceipts
  if (receiptDigest && nextReceipts.length) {
    const at = Math.max(...nextReceipts.map(entry => entry.at))
    void rememberReceiptLink(key, at)
  }
}

async function rememberReceiptLink(key, at) {
  try {
    const digest = await receiptDigest
    if (!digest) return
    const links = compactReceiptLinks(uni.getStorageSync(receiptLinksKey))
    uni.setStorageSync(receiptLinksKey, compactReceiptLinks([{ digest, key, at },
      ...links.filter(link => link.digest !== digest)]))
  } catch {
    // The primary receipt was already saved. The shortcut is optional.
  }
}

async function restoreUnavailableReceipts() {
  try {
    const digest = await receiptDigest
    if (!digest) return
    const link = compactReceiptLinks(uni.getStorageSync(receiptLinksKey)).find(entry => entry.digest === digest)
    if (!link) return
    savedReceipts.value = compactReceipts(uni.getStorageSync(link.key)?.receipts)
    if (savedReceipts.value.length) void loadReceipt(savedReceipts.value[0])
  } catch {
    // Leave the QR error visible when this device has no usable receipt.
  }
}

async function restoreOrders() {
  try {
    const data = uni.getStorageSync(orderStorageKey())
    const pending = data?.pending
    const age = Date.now() - pending?.at
    const recent = age >= 0 && age < 7 * 24 * 60 * 60 * 1000
    storeOrders(recent ? pending : null, compactReceipts(data?.receipts))
  } catch {
    return
  }
  if (savedReceipts.value.length) await loadReceipt(savedReceipts.value[0])
}

async function submitOrder() {
  if (!canSubmitOrder.value || sendingOrder.value || (!deliveryShopId.value && !confirmedTable?.id)) return
  orderError.value = ''
  if (!pendingOrder.value) {
    if (!quote.value || !draft.value.length) return
    try {
      storeOrders({
        requestId: newOrderRequestId(),
        expectedTotal: String(quote.value.total),
        ...(deliveryShopId.value ? { destinationId: destinationId.value } : {}),
        ...(quote.value.voucherCode ? { voucherCode: quote.value.voucherCode } : {}),
        at: Date.now(),
        items: draftOrderItems(),
      }, savedReceipts.value)
    } catch {
      orderError.value = 'Không lưu được mã gửi đơn trên trình duyệt. Vui lòng gọi nhân viên.'
      return
    }
  }

  const { requestId, expectedTotal, items, voucherCode: quotedVoucher } = pendingOrder.value
  sendingOrder.value = true
  try {
    const result = deliveryShopId.value
      ? await createGuestDelivery({ shopId: deliveryShopId.value, destinationId: pendingOrder.value.destinationId, requestId, expectedTotal, items }, publicRequest)
      : await createTableOrder({ token, requestId, expectedTotal, items,
          ...(quotedVoucher ? { voucherCode: quotedVoucher } : {}) }, publicRequest)
    if (!hasReceiptIdentity(result) || String(result.total) !== expectedTotal) throw new Error('Invalid order response')
    const entry = { requestId, orderId: result.orderId, numberId: result.numberId, at: Date.now() }
    storeOrders(null, compactReceipts([entry, ...savedReceipts.value.filter(saved => saved.orderId !== entry.orderId)]))
    draft.value = []
    voucherCode.value = ''
    clearQuote()
    await loadReceipt(entry)
  } catch (failure) {
    const code = Number(failure?.data?.code)
    if (code === 1009000101 || (quotedVoucher && code === 400)) {
      try {
        storeOrders(null, savedReceipts.value)
        clearQuote()
        orderError.value = code === 400
          ? 'Mã giảm giá chưa áp dụng được. Hãy kiểm tra mã và xem lại báo giá.'
          : 'Giá đã thay đổi. Vui lòng xem lại báo giá trước khi gửi đơn.'
      } catch {
        orderError.value = 'Không cập nhật được yêu cầu đã lưu. Vui lòng gọi nhân viên.'
      }
    } else {
      orderError.value = 'Chưa xác nhận được đơn. Hãy thử lại yêu cầu trên hoặc hỏi nhân viên.'
    }
  } finally {
    sendingOrder.value = false
  }
}

async function loadReceipt({ requestId, orderId }) {
  if (receiptLoading.value) return
  receiptLoading.value = true
  receipt.value = null
  receiptEntry.value = null
  vietQr.value = null
  vietQrError.value = ''
  receiptError.value = ''
  try {
    const response = deliveryShopId.value
      ? await getGuestDeliveryReceipt({ requestId, orderId }, publicRequest)
      : await getTableOrderReceipt({ requestId, orderId }, publicRequest)
    if (deliveryShopId.value && (typeof response?.address !== 'string' || !response.address.trim() ||
        vndAmount(response.deliveryFee) == null || !Number.isSafeInteger(response.distanceMeters) ||
        response.distanceMeters < 0)) throw new Error('Invalid delivery receipt')
    const parsed = parseReceipt(deliveryShopId.value && response
      ? { ...response, tableLabel: response.address, subtotal: response.total }
      : response, orderId)
    receipt.value = deliveryShopId.value && parsed
      ? { ...parsed, address: response.address, deliveryFee: response.deliveryFee, distanceMeters: response.distanceMeters }
      : parsed
    if (!receipt.value) throw new Error('Invalid receipt')
    receiptEntry.value = { requestId, orderId }
  } catch {
    receiptError.value = 'Không tải được trạng thái đơn. Vui lòng bấm xem đơn để thử lại.'
  } finally {
    receiptLoading.value = false
  }
}

function trustedCheckoutUrl(value) {
  try {
    const url = new URL(value)
    return url.origin === 'https://pay.payos.vn' && !url.username && !url.password ? url.href : ''
  } catch {
    return ''
  }
}

async function loadVietQr() {
  const entry = receiptEntry.value
  if (!vietQrEnabled || !entry || !receipt.value?.canPay || vietQrLoading.value) return
  const total = vndAmount(receipt.value.total)
  if (!total) return
  vietQrLoading.value = true
  vietQrError.value = ''
  try {
    const data = deliveryShopId.value
      ? await createGuestDeliveryVietQr(entry, publicRequest)
      : await createTableOrderVietQr(entry, publicRequest)
    const reference = String(data?.orderCode ?? '')
    if (data?.currency !== 'VND' || data.status !== 'PENDING' || vndAmount(data.amount) !== total ||
        !/^\d{1,16}$/.test(reference) || typeof data.simulated !== 'boolean') throw new Error('Invalid VietQR response')
    let image = ''
    const checkoutUrl = data.simulated ? '' : trustedCheckoutUrl(data.checkoutUrl)
    if (!data.simulated && typeof data.qrCode === 'string' && data.qrCode.length > 0 && data.qrCode.length <= 1024) {
      const { default: QRCode } = await import('qrcode')
      image = await QRCode.toDataURL(data.qrCode, { width: 384, margin: 4 })
    }
    if (!data.simulated && !image && !checkoutUrl) throw new Error('Missing payment code')
    if (receiptEntry.value === entry) vietQr.value = { reference, amount: total, simulated: data.simulated, image, checkoutUrl }
  } catch {
    if (receiptEntry.value === entry) vietQrError.value = 'Không lấy được mã thanh toán. Hãy làm mới trạng thái đơn hoặc hỏi nhân viên.'
  } finally {
    vietQrLoading.value = false
  }
}

async function loadMenu() {
  loading.value = true
  error.value = ''
  canRetry.value = false

  try {
    const resolved = deliveryShopId.value
      ? null
      : await resolveTable(token, publicRequest)
    const shopId = deliveryShopId.value || Number(resolved?.shopId)
    const tableId = Number(resolved?.tableId)
    if (!Number.isSafeInteger(shopId) || shopId <= 0 || shopId > 2147483647 ||
        (!deliveryShopId.value && (!Number.isSafeInteger(tableId) || tableId <= 0 ||
        typeof resolved?.label !== 'string' || !resolved.label.trim()))) {
      throw new Error('Invalid table response')
    }
    const branch = await getShop(shopId, publicRequest)
    if (Number(branch?.id) !== shopId || !branch.name) {
      error.value = 'Không tìm thấy chi nhánh. Vui lòng hỏi nhân viên.'
      return
    }
    const menu = await menuGoods({ shopId }, publicRequest)
    if (!Array.isArray(menu)) throw new Error('Invalid menu response')
    shop.value = branch
    confirmedTable = deliveryShopId.value ? null : { id: tableId, shopId }
    table.value = resolved?.label || ''
    categories.value = menu
      .filter(category => category.goodsList?.length > 0)
      .map(category => ({
        ...category,
        goodsList: category.goodsList.map(item => ({
          ...item,
          displayPrice: branch.currency === 'VND' ? formatVndPrice(item.price) : '',
        })),
      }))
    void restoreOrders()
  } catch (failure) {
    const unavailable = Number(failure?.data?.code ?? failure?.status) === 404
    error.value = unavailable
      ? (deliveryShopId.value ? 'Chi nhánh này chưa có thực đơn giao hàng.' : 'Mã QR này không còn dùng được. Vui lòng hỏi nhân viên.')
      : 'Không tải được thực đơn. Vui lòng thử lại.'
    canRetry.value = !unavailable
    await restoreUnavailableReceipts()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.vietqr-image {
  width: 12rem;
  height: 12rem;
  max-width: 100%;
}

.table-menu {
  box-sizing: border-box;
  min-height: 100vh;
  max-width: 44rem;
  margin: 0 auto;
  padding: 1rem;
  color: #202922;
  background: #f7f8f4;
  overflow-wrap: anywhere;
}

.menu-header,
.category,
.message {
  padding: 1rem;
  border-radius: 0.75rem;
  background: white;
}

.branch,
.table,
.help,
.category-name,
.item-name,
.item-price,
.description {
  display: block;
}

.branch {
  font-size: 1.5rem;
  font-weight: 700;
}

.table,
.category-name,
.item-name {
  font-weight: 600;
}

.help,
.item-price,
.description {
  margin-top: 0.25rem;
  color: #526256;
}

.category,
.menu-header + .message,
.retry {
  margin-top: 0.75rem;
}

.category-name {
  margin-bottom: 0.5rem;
  font-size: 1.125rem;
}

.menu-item {
  padding: 0.75rem 0;
  border-top: 1px solid #e4e8e2;
}

.retry {
  display: block;
}

.product-options {
  margin-top: 0.75rem;
  padding: 0.75rem;
  border-radius: 0.5rem;
  background: #f7f8f4;
}

.option-group {
  margin-bottom: 0.5rem;
}

.option-buttons {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.375rem;
  margin-block: 0.25rem;
}

.choice {
  min-height: 2.75rem;
  margin: 0.25rem 0.375rem 0.25rem 0;
  white-space: normal;
}

.choice.selected {
  color: white;
  background: #286449;
}

.voucher-input,
.note-input {
  min-height: 2.75rem;
  padding-inline: 0.625rem;
  border: 1px solid #687b71;
  border-radius: 0.375rem;
}

.quantity {
  min-width: 1.5rem;
  text-align: center;
}
</style>
