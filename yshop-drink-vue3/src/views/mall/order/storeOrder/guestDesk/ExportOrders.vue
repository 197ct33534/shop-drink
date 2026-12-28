<template>
  <template v-if="canExport">
    <el-button :loading="exporting" :disabled="shopId === undefined || !total" @click="save(false)">
      Xuất Excel
    </el-button>
    <el-button v-if="!delivery" :loading="exporting" :disabled="shopId === undefined || !total" @click="save(true)">
      Xuất riêng đơn QR
    </el-button>
  </template>
</template>

<script setup lang="ts">
import { exportDeskHistory, exportGuestOrderHistory } from '@/api/mall/order/storeOrder/guest'
import { exportGuestDeliveryOrders } from '@/api/mall/order/storeOrder/guestDelivery'
import download from '@/utils/download'
import { checkPermi } from '@/utils/permission'

/** Xuất mọi trang của danh sách theo đúng bộ lọc đang chọn. Tệp riêng chỉ gồm đơn khách quét QR tại bàn. */
const props = defineProps<{
  shopId?: number
  tableId?: number
  source?: 'QR' | 'COUNTER' | ''
  total: number
  delivery?: boolean
}>()
const canExport = computed(() => checkPermi(['order:store-order:export']))
const exporting = ref(false)

const save = async (qrOnly: boolean) => {
  const { shopId, tableId, source, delivery } = props
  if (shopId === undefined || exporting.value) return
  exporting.value = true
  try {
    const file = await (delivery
      ? exportGuestDeliveryOrders({ shopId })
      : qrOnly
        ? exportGuestOrderHistory({ shopId, tableId })
        : exportDeskHistory({ shopId, tableId, source }))
    download.excel(file, delivery ? 'don-qr-giao-hang.xlsx' : qrOnly ? 'don-qr-tai-ban.xlsx' : 'don-tai-quay.xlsx')
  } catch {
    // The API client reports the error.
  } finally {
    exporting.value = false
  }
}
</script>
