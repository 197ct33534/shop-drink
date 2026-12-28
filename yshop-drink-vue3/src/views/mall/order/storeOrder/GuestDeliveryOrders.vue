<template>
  <ContentWrap>
    <el-alert title="Môi trường mô phỏng. Địa chỉ, phí giao và giao dịch VietQR dùng dữ liệu thử." type="info" :closable="false" class="mb-4" />
    <el-form inline @submit.prevent="loadOrders">
      <el-form-item label="Chi nhánh">
        <el-select v-model="shopId" class="!w-240px" placeholder="Chọn chi nhánh"
          :loading="loadingShops" @change="changeShop">
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :disabled="shopId === undefined">Làm mới</el-button>
        <ExportOrders delivery :shop-id="shopId" :total="total" />
      </el-form-item>
    </el-form>
    <p v-if="shopId !== undefined" class="desk-live">
      <span :data-tone="lost ? 'danger' : undefined">{{ liveNote }}</span>
    </p>

    <el-table v-loading="loading" :data="orders" row-key="id"
      :empty-text="shopId === undefined ? 'Chọn chi nhánh để xem đơn' : 'Không có đơn giao hàng'">
      <el-table-column label="Mã đơn" prop="orderId" min-width="155" />
      <el-table-column label="Địa chỉ giao" prop="address" min-width="210" />
      <el-table-column label="Khoảng cách" min-width="115">
        <template #default="{ row }">{{ distance.format(row.distanceMeters / 1000) }} km</template>
      </el-table-column>
      <el-table-column label="Món cần pha chế" min-width="210">
        <template #default="{ row }">
          <ul v-if="row.items?.length" class="m-0 list-none p-0">
            <li v-for="(item, index) in row.items" :key="index" class="mb-2 last:mb-0">
              <strong>{{ item.quantity }} × {{ item.title }}</strong>
              <div v-if="item.options.length">{{ item.options.join(' · ') }}</div>
            </li>
          </ul>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="Phí giao" min-width="105">
        <template #default="{ row }">{{ formatMoney(row.deliveryFee, row.currency) }}</template>
      </el-table-column>
      <el-table-column label="Tổng tiền" min-width="110">
        <template #default="{ row }">{{ formatMoney(row.total, row.currency) }}</template>
      </el-table-column>
      <el-table-column label="Thanh toán" min-width="170">
        <template #default="{ row }">
          <div>{{ paymentMethods[row.paymentMethod] ?? '—' }}</div>
          <div>{{ paymentLabel(row) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="Tiến độ" min-width="130">
        <template #default="{ row }">{{ preparation[row.preparationStatus]?.label ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="Giờ đặt đơn" min-width="150">
        <template #default="{ row }">{{ formatDate(row.createTime, 'DD/MM/YYYY HH:mm') }}</template>
      </el-table-column>
      <el-table-column v-if="canPrepare || canCollect || canCancel" label="Thao tác" min-width="165">
        <template #default="{ row }">
          <div>
            <el-button v-if="canPrepare && nextPreparation(row)" type="primary" link
              :disabled="busyId !== undefined" @click="advance(row)">
              {{ preparation[row.preparationStatus].action }}
            </el-button>
          </div>
          <div>
            <el-button v-if="canCollect && dueAmount(row)" type="primary" link
              :disabled="busyId !== undefined" @click="collect(row, 'cash')">
              Ghi nhận thu tiền mặt
            </el-button>
          </div>
          <div>
            <el-button v-if="canCollect && dueAmount(row)" type="primary" link
              :disabled="busyId !== undefined" @click="collect(row, 'bank_transfer')">
              Đã nhận chuyển khoản
            </el-button>
          </div>
          <div>
            <el-button v-if="canCancel && isCancelable(row)" type="danger" link
              :disabled="busyId !== undefined" @click="openCancel(row)">
              Hủy đơn
            </el-button>
            <el-button v-else-if="canCancel && awaitsRefund(row)" type="primary" link
              :disabled="busyId !== undefined" @click="openRefund(row)">
              Đã trả tiền khách
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
    <Pagination v-model:page="pageNo" v-model:limit="pageSize" :total="total" @pagination="loadOrders" />
    <el-dialog v-model="cancelDialog" title="Xác nhận hủy đơn giao hàng" width="min(520px, 94vw)"
      :close-on-click-modal="false" :close-on-press-escape="busyId === undefined" :show-close="busyId === undefined">
      <template v-if="selectedOrder">
        <p>Mã đơn {{ selectedOrder.orderId }}</p>
        <RefundChoice v-if="refundsAtDesk" v-model="refundChoice" allow-later :paid-by="selectedOrder.paymentMethod"
          :amount="formatMoney(selectedOrder.total, selectedOrder.currency)" :disabled="busyId !== undefined" />
        <p v-else-if="selectedOrder.paymentStatus === 'PAID'">Giao dịch VietQR mô phỏng sẽ được đưa vào đối soát.</p>
        <p v-if="selectedOrder.preparationStatus === 'PENDING'">
          Các món chưa pha chế sẽ được hoàn vào tồn kho.
        </p>
      </template>
      <el-form @submit.prevent="cancelOrder">
        <el-form-item label="Lý do hủy" required>
          <el-input v-model="cancelReason" type="textarea" maxlength="255" show-word-limit
            :rows="3" :disabled="busyId !== undefined" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="busyId !== undefined" @click="cancelDialog = false">Quay lại</el-button>
        <el-button type="danger" :disabled="!cancelReason.trim() || (refundsAtDesk && !refundChoice) || busyId !== undefined" :loading="busyId !== undefined"
          @click="cancelOrder">Xác nhận hủy</el-button>
      </template>
    </el-dialog>
    <RefundDialog v-model="refundDialog" :order="selectedOrder" :save="confirmDeliveryRefund" @done="loadOrders" />
  </ContentWrap>
</template>

<script setup lang="ts">
import { getGuestOrderShops, type GuestOrderShop, type GuestPreparationStatus } from '@/api/mall/order/storeOrder/guest'
import {
  cancelDeliveryOrder,
  confirmDeliveryCash,
  confirmDeliveryRefund,
  confirmDeliveryTransfer,
  getGuestDeliveryOrders,
  setDeliveryPreparation,
  type GuestDeliveryOrder
} from '@/api/mall/order/storeOrder/guestDelivery'
import { formatMoney, normalizeVndAmount } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { checkPermi } from '@/utils/permission'
import ExportOrders from './guestDesk/ExportOrders.vue'
import RefundChoice, { type RefundDecision } from './guestDesk/RefundChoice.vue'
import RefundDialog from './guestDesk/RefundDialog.vue'
import { awaitsRefund, paymentLabel, transferPrompt } from './guestDesk/status'
import { useAutoRefresh } from './guestDesk/autoRefresh'

const distance = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 3 })
const paymentMethods: Record<string, string> = {
  cash: 'Tiền mặt khi giao',
  bank_transfer: 'Chuyển khoản',
  vietqr_simulated: 'VietQR mô phỏng'
}
const preparation: Record<GuestPreparationStatus, {
  label: string
  next?: GuestPreparationStatus
  action?: string
}> = {
  PENDING: { label: 'Chờ pha chế', next: 'PREPARING', action: 'Bắt đầu pha chế' },
  PREPARING: { label: 'Đang pha chế', next: 'READY', action: 'Món đã sẵn sàng' },
  READY: { label: 'Sẵn sàng giao', next: 'COMPLETED', action: 'Xác nhận đã giao' },
  COMPLETED: { label: 'Đã giao' },
  CANCELED: { label: 'Đã hủy' }
}

const message = useMessage()
const canPrepare = computed(() => checkPermi(['order:store-order:guest-prepare']))
const canCollect = computed(() => checkPermi(['order:store-order:guest-cash']))
const canCancel = computed(() => checkPermi(['order:store-order:guest-cancel']))
const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const loadingShops = ref(false)
const orders = ref<GuestDeliveryOrder[]>([])
const pageNo = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const busyId = ref<number>()
const cancelDialog = ref(false)
const selectedOrder = ref<GuestDeliveryOrder>()
const cancelReason = ref('')
const refundChoice = ref<RefundDecision>()
const refundDialog = ref(false)
const refundsAtDesk = computed(() =>
  selectedOrder.value?.paymentStatus === 'PAID' && selectedOrder.value.paymentMethod !== 'vietqr_simulated')
let requestId = 0
let confirming = false

// `quiet` là lượt tự cập nhật: không che màn hình.
const fetchOrders = async (quiet: boolean) => {
  const sequence = ++requestId
  if (shopId.value === undefined) return
  if (!quiet) loading.value = true
  try {
    const result = await getGuestDeliveryOrders({ shopId: shopId.value, pageNo: pageNo.value, pageSize: pageSize.value }, quiet)
    if (sequence === requestId) {
      orders.value = result.list
      total.value = result.total
      synced()
    }
  } finally {
    if (!quiet && sequence === requestId) loading.value = false
  }
}

const loadOrders = () => fetchOrders(false)

const { lost, liveNote, synced } = useAutoRefresh(
  () => fetchOrders(true),
  () => shopId.value === undefined || loading.value || busyId.value !== undefined || cancelDialog.value || refundDialog.value || confirming
)

const changeShop = () => {
  orders.value = []
  total.value = 0
  pageNo.value = 1
  return loadOrders()
}

const nextPreparation = (row: GuestDeliveryOrder) => preparation[row.preparationStatus]?.next
const isCancelable = (row: GuestDeliveryOrder) =>
  row.preparationStatus !== 'CANCELED' &&
  (row.paymentStatus === 'UNPAID' || row.paymentStatus === 'PAID')
const dueAmount = (row: GuestDeliveryOrder) =>
  row.paymentMethod === 'cash' && row.paymentStatus === 'UNPAID' && row.preparationStatus !== 'CANCELED'
    ? normalizeVndAmount(row.total)
    : null

const runAction = async (row: GuestDeliveryOrder, action: () => Promise<unknown>, success: string) => {
  if (busyId.value !== undefined) return
  busyId.value = row.id
  try {
    await action()
    message.success(success)
  } finally {
    busyId.value = undefined
    await loadOrders()
  }
}

const advance = async (row: GuestDeliveryOrder) => {
  const next = nextPreparation(row)
  if (next) {
    await runAction(row, () => setDeliveryPreparation(row.id, row.shopId, next), 'Đã cập nhật tiến độ')
  }
}

const collect = async (row: GuestDeliveryOrder, method: 'cash' | 'bank_transfer') => {
  const amount = dueAmount(row)
  if (!amount) return
  const transfer = method === 'bank_transfer'
  const money = formatMoney(amount, row.currency)
  confirming = true
  try {
    await message.confirm(transfer
      ? transferPrompt(money, row.orderId)
      : `Xác nhận đã thu ${money} tiền mặt cho đơn ${row.orderId}?`)
  } catch {
    return
  } finally {
    confirming = false
  }
  await runAction(row, () => (transfer ? confirmDeliveryTransfer : confirmDeliveryCash)(row.id, row.shopId, amount),
    transfer ? 'Đã ghi nhận chuyển khoản' : 'Đã ghi nhận thu tiền mặt')
}

const openCancel = (row: GuestDeliveryOrder) => {
  selectedOrder.value = row
  cancelReason.value = ''
  refundChoice.value = undefined
  cancelDialog.value = true
}

const openRefund = (row: GuestDeliveryOrder) => {
  selectedOrder.value = row
  refundDialog.value = true
}

const cancelOrder = async () => {
  const row = selectedOrder.value
  const reason = cancelReason.value.trim()
  if (!row || !reason || (row.paymentStatus !== 'UNPAID' && row.paymentStatus !== 'PAID')) return
  const expectedPaymentStatus = row.paymentStatus
  if (refundsAtDesk.value && !refundChoice.value) return
  const refundMethod = refundsAtDesk.value && refundChoice.value !== 'later' ? refundChoice.value : undefined
  await runAction(row, async () => {
    await cancelDeliveryOrder({
      id: row.id,
      shopId: row.shopId,
      reason,
      expectedPaymentStatus,
      expectedPreparationStatus: row.preparationStatus,
      refundMethod
    })
    cancelDialog.value = false
  }, 'Đã hủy đơn giao hàng')
}

onMounted(async () => {
  loadingShops.value = true
  try {
    shops.value = await getGuestOrderShops()
    shopId.value = shops.value[0]?.id
    await loadOrders()
  } finally {
    loadingShops.value = false
  }
})
</script>
