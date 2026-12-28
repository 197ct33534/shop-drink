<template>
  <section v-loading="loading" class="desk-panel" :aria-busy="loading">
    <h2>Đối soát theo khoảng giờ</h2>
    <el-form class="desk-tools" inline @submit.prevent="loadShift">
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
        <el-button class="desk-primary" native-type="submit" :loading="loading" :disabled="!validRange">
          Xem đối soát
        </el-button>
      </el-form-item>
    </el-form>
    <p class="desk-subtle">Giờ Việt Nam (UTC+7). Khoảng đối soát tối đa 24 giờ.</p>
    <ShiftTotals v-if="result" :totals="result" />
    <DeskEmpty v-else :message="loading ? 'Đang tải số liệu…' : 'Chọn chi nhánh và khoảng giờ để xem số liệu ca'" />
  </section>
</template>

<script setup lang="ts">
import { getGuestCashShift, getGuestOrderShops, type GuestCashShift, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import DeskEmpty from './guestDesk/DeskEmpty.vue'
import ShiftTotals from './shift/ShiftTotals.vue'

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
