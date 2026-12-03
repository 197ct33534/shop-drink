<template>
  <ContentWrap>
    <el-form inline @submit.prevent="loadShift">
      <el-form-item label="Chi nhánh">
        <el-select v-model="shopId" placeholder="Chọn chi nhánh" class="!w-240px">
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="Từ giờ">
        <el-date-picker
          v-model="from"
          type="datetime"
          format="DD/MM/YYYY HH:mm:ss"
          value-format="YYYY-MM-DD[T]HH:mm:ss"
        />
      </el-form-item>
      <el-form-item label="Đến trước giờ">
        <el-date-picker
          v-model="to"
          type="datetime"
          format="DD/MM/YYYY HH:mm:ss"
          value-format="YYYY-MM-DD[T]HH:mm:ss"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" native-type="submit" :loading="loading" :disabled="!validRange">
          Xem đối soát
        </el-button>
      </el-form-item>
    </el-form>
    <p class="mb-4">Giờ Việt Nam (UTC+7). Khoảng đối soát tối đa 24 giờ.</p>
    <el-descriptions v-if="result" title="Đối soát tiền mặt" :column="1" border>
      <el-descriptions-item label="Đã thu">{{ formatMoney(result.gross, result.currency) }}</el-descriptions-item>
      <el-descriptions-item label="Đã hoàn">{{ formatMoney(result.refund, result.currency) }}</el-descriptions-item>
      <el-descriptions-item label="Thực thu">{{ formatMoney(result.net, result.currency) }}</el-descriptions-item>
      <el-descriptions-item label="Lượt thu">{{ result.captureCount }}</el-descriptions-item>
      <el-descriptions-item label="Lượt hoàn">{{ result.refundCount }}</el-descriptions-item>
    </el-descriptions>
    <el-descriptions
      v-if="result?.vietQr"
      title="Đối soát VietQR mô phỏng"
      class="mt-5"
      :column="1"
      border
    >
      <el-descriptions-item label="Đã ghi nhận">
        {{ formatMoney(result.vietQr.settled, result.currency) }}
      </el-descriptions-item>
      <el-descriptions-item label="Giao dịch đã ghi nhận">
        {{ result.vietQr.settledCount }}
      </el-descriptions-item>
      <el-descriptions-item label="Ngoại lệ (VND)">
        {{ formatMoney(result.vietQr.review, result.currency) }}
      </el-descriptions-item>
      <el-descriptions-item label="Lượt ngoại lệ">
        {{ result.vietQr.reviewCount }}
      </el-descriptions-item>
    </el-descriptions>
  </ContentWrap>
</template>

<script setup lang="ts">
import { getGuestCashShift, getGuestOrderShops, type GuestCashShift, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { formatMoney } from '@/utils/formatMoney'

const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const vietnamNow = new Date(Date.now() + 7 * 60 * 60 * 1000).toISOString().slice(0, 19)
const from = ref(vietnamNow.slice(0, 10) + 'T00:00:00')
const to = ref(vietnamNow)
const loading = ref(false)
const result = ref<GuestCashShift>()
const validRange = computed(() => {
  if (shopId.value === undefined || !from.value || !to.value) return false
  const duration = Date.parse(to.value + '+07:00') - Date.parse(from.value + '+07:00')
  return duration > 0 && duration <= 24 * 60 * 60 * 1000
})
let latestRequest = 0

watch([shopId, from, to], () => {
  latestRequest++
  result.value = undefined
  loading.value = false
}, { flush: 'sync' })

const loadShift = async () => {
  if (!validRange.value || shopId.value === undefined || loading.value) return
  const requestId = ++latestRequest
  loading.value = true
  result.value = undefined
  try {
    const report = await getGuestCashShift(shopId.value, from.value, to.value)
    if (requestId === latestRequest) result.value = report
  } catch {
    // The API client reports the error.
  } finally {
    if (requestId === latestRequest) loading.value = false
  }
}

onMounted(async () => {
  try {
    shops.value = await getGuestOrderShops()
    if (shops.value.length === 1) shopId.value = shops.value[0].id
  } catch {
    // The API client reports the error.
  }
})
</script>
