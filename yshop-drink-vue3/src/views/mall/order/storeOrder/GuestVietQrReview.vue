<template>
  <section class="desk-panel">
    <h2>Ngoại lệ VietQR</h2>
    <el-form class="desk-tools" inline @submit.prevent="refresh">
      <el-form-item label="Chi nhánh">
        <el-select v-model="shopId" placeholder="Chọn chi nhánh" class="!w-240px" @change="refresh">
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="Trạng thái">
        <el-select v-model="filter" class="!w-180px" @change="refresh">
          <el-option value="pending" label="Cần kiểm tra" />
          <el-option value="reviewed" label="Đã kiểm tra" />
          <el-option value="all" label="Tất cả" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :disabled="!shopId">Làm mới</el-button>
      </el-form-item>
    </el-form>

    <el-alert v-if="unverified.length" class="desk-review-summary" type="warning" :closable="false" show-icon title="Có mã VietQR chưa hỏi lại được payOS">
      Tìm các khoản này trong ứng dụng ngân hàng của quán:
      <template v-for="(item, index) in unverified" :key="item.orderCode">{{ index ? '; ' : '' }}đơn #{{ item.orderNumber ?? '?' }}, {{ formatMoney(item.amount, 'VND') }}, lúc {{ formatDate(new Date(item.createdAt), 'HH:mm DD/MM') }}</template>.
    </el-alert>
    <el-alert v-if="loadError" class="desk-review-summary" :title="loadError" type="error" :closable="false" show-icon />
    <el-table class="desk-table" v-loading="loading" :data="rows" row-key="id" :empty-text="emptyText">
      <el-table-column label="Giao dịch" min-width="156">
        <template #default="{ row }">
          <strong>{{ row.reference }}</strong>
          <div class="desk-subtle">{{ formatDate(row.receivedAt, 'HH:mm · DD/MM/YYYY') }}</div>
        </template>
      </el-table-column>
      <el-table-column label="Đơn" min-width="132">
        <template #default="{ row }">
          <strong v-if="row.orderNumber">#{{ row.orderNumber }}</strong>
          <span v-else>Không tra ra đơn</span>
          <div class="desk-subtle">Mã thanh toán {{ row.orderCode }}</div>
        </template>
      </el-table-column>
      <el-table-column label="Số tiền" min-width="136">
        <template #default="{ row }">
          <strong>{{ showAmount(row.amount, row.currency) }}</strong>
          <div class="desk-subtle">Cần thu {{ formatMoney(row.expectedAmount, 'VND') }}</div>
        </template>
      </el-table-column>
      <el-table-column label="Lý do" min-width="124">
        <template #default="{ row }">{{ reasons[row.reason] ?? row.reason }}</template>
      </el-table-column>
      <el-table-column label="Kiểm tra" min-width="164">
        <template #default="{ row }">
          <div class="desk-review-status">
            <DeskBadge :tone="row.reviewed ? 'done' : 'pending'">
              {{ row.reviewed ? 'Đã kiểm tra' : 'Cần kiểm tra' }}
            </DeskBadge>
            <template v-if="row.reviewed">
              <div v-if="row.reviewReason" class="break-words">{{ row.reviewReason }}</div>
              <small v-if="row.reviewedAt" class="desk-subtle">
                {{ formatDate(row.reviewedAt, 'HH:mm · DD/MM/YYYY') }}
              </small>
            </template>
            <el-button v-else link type="primary" @click="openReview(row)">Ghi nhận kiểm tra</el-button>
          </div>
        </template>
      </el-table-column>
      <template #empty><DeskEmpty v-if="!loadError" :message="emptyText" /></template>
    </el-table>
    <Pagination v-model:page="pageNo" v-model:limit="pageSize" :total="total" @pagination="load" />

    <el-dialog
      v-model="dialog"
      title="Ghi nhận kiểm tra VietQR"
      width="min(520px, 94vw)"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
    >
      <p>Tham chiếu {{ selected?.reference }}. Thao tác này chỉ lưu ghi chú đối soát, không đổi đơn và không trả tiền cho khách. Trả lại tiền thừa thì chuyển từ ứng dụng ngân hàng của quán trước.</p>
      <el-form @submit.prevent="saveReview">
        <el-form-item label="Ghi chú kiểm tra" required>
          <el-input v-model="note" type="textarea" :rows="3" maxlength="200" show-word-limit :disabled="saving" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialog = false">Quay lại</el-button>
        <el-button type="primary" :disabled="!note.trim()" :loading="saving" @click="saveReview">
          Lưu ghi chú
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { getGuestOrderShops, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { getUnverifiedTransfers, getVietQrReviews, markVietQrReviewed, type UnverifiedTransfer, type VietQrReview } from '@/api/mall/order/storeOrder/vietQrReview'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import DeskBadge from './guestDesk/DeskBadge.vue'
import DeskEmpty from './guestDesk/DeskEmpty.vue'

const reasons: Record<string, string> = {
  AMOUNT_SHORT: 'Chuyển thiếu',
  AMOUNT_OVER: 'Chuyển thừa',
  AMOUNT_MISMATCH: 'Sai số tiền',
  LINK_MISMATCH: 'Sai mã yêu cầu thanh toán',
  RECEIVER_MISMATCH: 'Sai tài khoản nhận',
  CURRENCY_MISMATCH: 'Sai đơn vị tiền',
  ORDER_NOT_FOUND: 'Không tìm thấy đơn',
  ORDER_CLOSED: 'Đơn đã đóng',
  ALREADY_PAID: 'Đơn đã thanh toán',
  PARTIALLY_PAID: 'Quầy đã thu một phần của đơn',
  EXPIRED: 'Yêu cầu thanh toán đã hết hạn'
}

const showAmount = (amount: string, currency: string) => {
  if (currency === 'VND' || currency === 'CNY') return formatMoney(amount, currency)
  return [amount, currency].filter(Boolean).join(' ') || '—'
}

const message = useMessage()
const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const filter = ref<'pending' | 'reviewed' | 'all'>('pending')
const rows = ref<VietQrReview[]>([])
const unverified = ref<UnverifiedTransfer[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const loading = ref(false)
const loadError = ref('')
const emptyText = computed(() => {
  if (loadError.value) return '—'
  return shopId.value ? 'Không có ngoại lệ trong bộ lọc' : 'Chọn chi nhánh để xem ngoại lệ'
})
let latestRequest = 0

const load = async () => {
  const shop = shopId.value
  if (!shop) return
  const requestId = ++latestRequest
  getUnverifiedTransfers(shop).then((list) => { if (requestId === latestRequest) unverified.value = list }).catch(() => undefined)
  const reviewed = filter.value === 'all' ? undefined : filter.value === 'reviewed'
  loading.value = true
  loadError.value = ''
  rows.value = []
  try {
    const result = await getVietQrReviews(shop, pageNo.value, pageSize.value, reviewed)
    if (requestId !== latestRequest) return
    total.value = result.total
    if (pageNo.value > 1 && !result.list.length) {
      pageNo.value = Math.max(1, Math.ceil(result.total / pageSize.value))
      await load()
      return
    }
    rows.value = result.list
  } catch {
    if (requestId === latestRequest) {
      total.value = 0
      loadError.value = 'Không tải được danh sách ngoại lệ VietQR'
    }
  } finally {
    if (requestId === latestRequest) loading.value = false
  }
}

const refresh = () => {
  pageNo.value = 1
  return load()
}

const dialog = ref(false)
const selected = ref<VietQrReview>()
const note = ref('')
const saving = ref(false)
const openReview = (entry: VietQrReview) => {
  if (entry.reviewed || saving.value) return
  selected.value = entry
  note.value = ''
  dialog.value = true
}

const saveReview = async () => {
  const entry = selected.value
  const shop = shopId.value
  const reason = note.value.trim()
  if (!entry || !shop || !reason || saving.value) return
  saving.value = true
  try {
    await markVietQrReviewed(entry.id, shop, reason)
    dialog.value = false
    message.success('Đã lưu ghi chú kiểm tra')
    await load()
  } catch {
    // The API client reports the error and keeps the note available.
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try {
    shops.value = await getGuestOrderShops()
    if (shops.value.length === 1) {
      shopId.value = shops.value[0].id
      await refresh()
    }
  } catch {
    loadError.value = 'Không tải được danh sách chi nhánh'
  }
})
</script>
