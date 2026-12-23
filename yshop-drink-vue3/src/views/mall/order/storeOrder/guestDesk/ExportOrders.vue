<template>
  <el-button v-if="canExport" :loading="exporting" :disabled="shopId === undefined || !total" @click="save">
    Xuất Excel
  </el-button>
</template>

<script setup lang="ts">
import { exportGuestOrderHistory } from '@/api/mall/order/storeOrder/guest'
import { exportGuestDeliveryOrders } from '@/api/mall/order/storeOrder/guestDelivery'
import download from '@/utils/download'
import { checkPermi } from '@/utils/permission'

/** Xuất mọi trang của danh sách theo đúng chi nhánh và bàn đang chọn. */
const props = defineProps<{ shopId?: number; tableId?: number; total: number; delivery?: boolean }>()
const canExport = computed(() => checkPermi(['order:store-order:export']))
const exporting = ref(false)

const save = async () => {
  const { shopId, tableId, delivery } = props
  if (shopId === undefined || exporting.value) return
  exporting.value = true
  try {
    const file = await (delivery
      ? exportGuestDeliveryOrders({ shopId })
      : exportGuestOrderHistory({ shopId, tableId }))
    download.excel(file, delivery ? 'don-qr-giao-hang.xlsx' : 'don-qr-tai-ban.xlsx')
  } catch {
    // The API client reports the error.
  } finally {
    exporting.value = false
  }
}
</script>
