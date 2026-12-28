<template>
  <section v-loading="loading" class="desk-panel shift" :aria-busy="loading">
    <h2>Ca bán hàng</h2>
    <el-form class="desk-tools" inline @submit.prevent="load()">
      <el-form-item label="Chi nhánh">
        <el-select v-model="shopId" placeholder="Chọn chi nhánh" class="!w-240px">
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :disabled="shopId === undefined">Làm mới</el-button>
      </el-form-item>
    </el-form>

    <template v-if="current">
      <p v-if="current.outside.entries" class="shift__warning" role="status">
        Hôm nay có {{ current.outside.entries }} khoản tiền mặt ghi khi chưa mở ca, tổng
        {{ formatMoney(current.outside.net, 'VND') }}. Khoản này không nằm trong ca nào. Khi đếm két, tính riêng số tiền này.
      </p>

      <p v-if="current.outsideTransfers.entries" class="desk-subtle" role="status">
        Hôm nay có {{ current.outsideTransfers.entries }} khoản chuyển khoản ghi khi chưa mở ca, tổng
        {{ formatMoney(current.outsideTransfers.net, 'VND') }}, không nằm trong ca nào. Xem đủ ở phần Đối soát theo khoảng giờ.
      </p>

      <form v-if="!current.shift" class="shift__open" @submit.prevent="submitOpen">
        <p>Chưa có ca nào đang mở.</p>
        <label>
          <span>Tiền mặt đầu ca trong két</span>
          <MoneyInput v-model="openingCash" :disabled="saving" />
        </label>
        <p v-if="current.lastClose" class="desk-subtle">
          Ca trước đếm được {{ formatMoney(current.lastClose.countedCash, 'VND') }} lúc
          {{ formatDate(new Date(current.lastClose.closedAt), 'HH:mm · DD/MM/YYYY') }}.
        </p>
        <el-button class="desk-primary" native-type="submit" :loading="saving" :disabled="openingCash === undefined">Mở ca</el-button>
      </form>

      <template v-else>
        <p>
          <DeskBadge tone="done">Đang mở</DeskBadge>
          Mở lúc {{ formatDate(new Date(current.shift.openedAt), 'HH:mm · DD/MM/YYYY') }} bởi {{ current.shift.openedBy ?? 'nhân viên' }}
        </p>
        <DrawerSummary :shift="current.shift" />
        <div class="desk-inline-actions shift__actions">
          <el-button @click="openMovement('IN')">Thu khác</el-button>
          <el-button @click="openMovement('OUT')">Chi khác</el-button>
          <el-button class="desk-cta" @click="openClose">Đóng ca</el-button>
        </div>
        <ShiftTotals :totals="current.shift.totals" />
      </template>
    </template>
    <DeskEmpty v-else :message="loading ? 'Đang tải ca…' : 'Chọn chi nhánh để xem ca'" />

    <template v-if="closed.length">
      <h3>Các ca đã đóng</h3>
      <el-table :data="closed" class="desk-table" row-key="id">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="shift__detail">
              <DrawerSummary :shift="row" />
              <ShiftTotals :totals="row.totals" />
            </div>
          </template>
        </el-table-column>
        <el-table-column label="Mở ca" min-width="150">
          <template #default="{ row }">{{ formatDate(new Date(row.openedAt), 'HH:mm · DD/MM/YYYY') }}<br />{{ row.openedBy }}</template>
        </el-table-column>
        <el-table-column label="Đóng ca" min-width="150">
          <template #default="{ row }">{{ formatDate(new Date(row.closedAt), 'HH:mm · DD/MM/YYYY') }}<br />{{ row.closedBy }}</template>
        </el-table-column>
        <el-table-column label="Tiền theo sổ" min-width="120">
          <template #default="{ row }">{{ formatMoney(row.expectedCash, 'VND') }}</template>
        </el-table-column>
        <el-table-column label="Đếm được" min-width="120">
          <template #default="{ row }">{{ formatMoney(row.countedCash, 'VND') }}</template>
        </el-table-column>
        <el-table-column label="Chênh lệch" min-width="140">
          <template #default="{ row }">
            <DeskBadge :tone="row.difference === '0' ? 'done' : 'danger'">{{ describeDifference(row.difference) }}</DeskBadge>
            <p v-if="row.note" class="desk-subtle">{{ row.note }}</p>
          </template>
        </el-table-column>
      </el-table>
      <Pagination v-model:page="pageNo" v-model:limit="pageSize" :total="total" @pagination="loadHistory" />
    </template>

    <el-dialog v-model="movementDialog" :title="direction === 'IN' ? 'Thu khác' : 'Chi khác'" width="min(460px, 94vw)" :close-on-click-modal="false">
      <form id="shift-movement" class="shift__form" @submit.prevent="submitMovement">
        <p class="desk-subtle">Chỉ ghi tiền mặt ra vào két, không phải tiền của đơn hàng. Khoản đã ghi không sửa được.</p>
        <label><span>Số tiền</span><MoneyInput v-model="movementAmount" :disabled="saving" /></label>
        <label>
          <span>Lý do</span>
          <el-input v-model="movementReason" maxlength="255" :disabled="saving" :placeholder="direction === 'IN' ? 'Ví dụ: thêm tiền lẻ' : 'Ví dụ: mua đá'" />
        </label>
      </form>
      <template #footer>
        <el-button :disabled="saving" @click="movementDialog = false">Quay lại</el-button>
        <el-button type="primary" native-type="submit" form="shift-movement" :loading="saving" :disabled="!movementAmount || !movementReason.trim()">Ghi nhận</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="closeDialog" title="Đóng ca" width="min(520px, 94vw)" :close-on-click-modal="false">
      <form v-if="current?.shift" id="shift-close" class="shift__form" @submit.prevent="submitClose">
        <p v-if="current.unpaidOrders || current.awaitingRefunds" class="shift__warning" role="status">
          Còn {{ current.unpaidOrders }} đơn chưa thu và {{ current.awaitingRefunds }} đơn chờ hoàn tiền. Các khoản này sẽ tính vào ca sau.
        </p>
        <p v-if="current.pendingTransfers || current.openCodes" class="shift__warning" role="status">
          <template v-if="current.pendingTransfers">Còn {{ current.pendingTransfers }} khoản VietQR chưa xử lý ở tab Ngoại lệ VietQR. </template>
          <template v-if="current.openCodes">{{ current.openCodes }} đơn khách đang mở mã VietQR, tiền tới sau khi đóng ca sẽ không vào ca này.</template>
        </p>
        <DrawerSummary :shift="current.shift" />
        <label><span>Tiền mặt đếm được trong két</span><MoneyInput v-model="countedCash" :disabled="saving" /></label>
        <p v-if="difference !== undefined" class="shift__difference" aria-live="polite">
          <span>Chênh lệch</span><strong>{{ describeDifference(String(difference)) }}</strong>
        </p>
        <label>
          <span>{{ difference ? 'Lý do chênh lệch' : 'Ghi chú (không bắt buộc)' }}</span>
          <el-input v-model="closeNote" maxlength="255" :disabled="saving" />
        </label>
      </form>
      <template #footer>
        <el-button :disabled="saving" @click="closeDialog = false">Quay lại</el-button>
        <el-button type="primary" native-type="submit" form="shift-close" :loading="saving" :disabled="difference === undefined || (difference !== 0 && !closeNote.trim())">Chốt ca</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import {
  addMovement,
  closeShift,
  getCurrentShift,
  getShiftHistory,
  openShift,
  type CurrentShift,
  type ShiftReport
} from '@/api/mall/order/storeOrder/cashShift'
import { getGuestOrderShops, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import DeskBadge from '../guestDesk/DeskBadge.vue'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import { newRequestId } from '../counter/cart.mjs'
import DrawerSummary from './DrawerSummary.vue'
import MoneyInput from './MoneyInput.vue'
import ShiftTotals from './ShiftTotals.vue'
import { describeDifference } from './difference'

const message = useMessage()
const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const loading = ref(false)
const saving = ref(false)
const current = ref<CurrentShift>()
const closed = ref<ShiftReport[]>([])
const pageNo = ref(1)
const pageSize = ref(10)
const total = ref(0)
let latestRequest = 0

const loadHistory = async () => {
  if (shopId.value === undefined) return
  const branch = shopId.value
  const page = await getShiftHistory({ shopId: branch, pageNo: pageNo.value, pageSize: pageSize.value }).catch(() => undefined)
  if (!page || branch !== shopId.value) return
  closed.value = page.list
  total.value = page.total
}
const load = async () => {
  const branch = shopId.value
  if (branch === undefined) return
  const request = ++latestRequest
  loading.value = true
  try {
    const [latest] = await Promise.all([getCurrentShift(branch), loadHistory()])
    if (request === latestRequest) current.value = latest
  } catch {
    // The API client reports the error.
  } finally {
    if (request === latestRequest) loading.value = false
  }
}
watch(shopId, () => {
  current.value = undefined
  closed.value = []
  pageNo.value = 1
  openingCash.value = undefined
  void load()
})

/** Chạy một thao tác rồi tải lại, kể cả khi lỗi, vì người khác có thể vừa đổi ca. */
const run = async (action: () => Promise<unknown>, success: string) => {
  if (saving.value) return false
  saving.value = true
  try {
    await action()
    message.success(success)
    return true
  } catch {
    return false // The API client reports the error.
  } finally {
    await load()
    saving.value = false
  }
}

const openingCash = ref<number>()
const submitOpen = () => {
  if (shopId.value === undefined || openingCash.value === undefined) return
  const [branch, amount] = [shopId.value, String(openingCash.value)]
  return run(() => openShift(branch, amount), 'Đã mở ca')
}

const movementDialog = ref(false)
const direction = ref<'IN' | 'OUT'>('OUT')
const movementAmount = ref<number>()
const movementReason = ref('')
let movementRequest = ''
const openMovement = (value: 'IN' | 'OUT') => {
  direction.value = value
  movementAmount.value = undefined
  movementReason.value = ''
  movementRequest = newRequestId()
  movementDialog.value = true
}
const submitMovement = async () => {
  const shift = current.value?.shift
  const reason = movementReason.value.trim()
  if (!shift || !movementAmount.value || !reason) return
  // Giữ hộp thoại và mã yêu cầu khi lỗi, để bấm lại không ghi hai lần.
  const saved = await run(() => addMovement({
    shopId: shift.shopId, shiftId: shift.id, direction: direction.value, amount: String(movementAmount.value), reason, requestId: movementRequest
  }), 'Đã ghi nhận')
  if (saved) movementDialog.value = false
}

const closeDialog = ref(false)
const countedCash = ref<number>()
const closeNote = ref('')
const difference = computed(() => {
  const shift = current.value?.shift
  return shift && countedCash.value !== undefined ? countedCash.value - Number(shift.expectedCash) : undefined
})
const openClose = async () => {
  countedCash.value = undefined
  closeNote.value = ''
  await load() // Chốt trên số liệu mới nhất
  if (current.value?.shift) closeDialog.value = true
}
const submitClose = async () => {
  const shift = current.value?.shift
  const note = closeNote.value.trim()
  if (!shift || countedCash.value === undefined || (difference.value !== 0 && !note)) return
  const saved = await run(() => closeShift({
    shopId: shift.shopId, shiftId: shift.id, countedCash: String(countedCash.value), expectedCash: shift.expectedCash, ...(note ? { note } : {})
  }), 'Đã đóng ca')
  if (saved) {
    closeDialog.value = false
    openingCash.value = undefined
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

<style scoped>
.shift {
  margin-bottom: var(--sd-s3);
}

.shift__open,
.shift__form {
  display: grid;
  gap: var(--sd-s3);
}

.shift__open {
  max-width: 420px;
  margin-top: var(--sd-s3);
}

.shift__open > *,
.shift__form > * {
  margin: 0;
}

.shift label {
  display: grid;
  gap: var(--sd-s2);
  font-weight: var(--sd-fw-semi);
}

.shift__warning {
  margin: var(--sd-s3) 0;
  padding: var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--sd-pending-soft);
}

.shift__actions {
  margin-top: var(--sd-s3);
  row-gap: var(--sd-s2);
}

.shift__detail {
  padding: 0 var(--sd-s4) var(--sd-s4);
}

.shift__difference {
  display: flex;
  justify-content: space-between;
  font-size: var(--sd-fs-h2);
}
</style>
