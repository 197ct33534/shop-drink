<template>
  <ContentWrap>
    <el-form inline @submit.prevent="refresh">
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

    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon />
    <el-table v-loading="loading" :data="rows" row-key="id" :empty-text="emptyText">
      <el-table-column label="Tham chiếu giao dịch" prop="reference" min-width="160" show-overflow-tooltip />
      <el-table-column label="Mã đơn" prop="orderCode" min-width="155" show-overflow-tooltip />
      <el-table-column label="Số tiền báo về" min-width="135">
        <template #default="{ row }">
          {{ showAmount(row.amount, row.currency) }}
        </template>
      </el-table-column>
      <el-table-column label="Số tiền cần thu" min-width="135">
        <template #default="{ row }">{{ formatMoney(row.expectedAmount, 'VND') }}</template>
      </el-table-column>
      <el-table-column label="Lý do" min-width="185">
        <template #default="{ row }">{{ reasons[row.reason] ?? row.reason }}</template>
      </el-table-column>
      <el-table-column label="Giờ nhận" min-width="140">
        <template #default="{ row }">{{ formatDate(row.receivedAt, 'DD/MM/YYYY HH:mm') }}</template>
      </el-table-column>
      <el-table-column label="Kiểm tra" min-width="155">
        <template #default="{ row }">
          <template v-if="row.reviewed">
            <el-tag type="success">Đã kiểm tra</el-tag>
            <div v-if="row.reviewReason" class="break-words">{{ row.reviewReason }}</div>
            <small v-if="row.reviewedAt">{{ formatDate(row.reviewedAt, 'DD/MM/YYYY HH:mm') }}</small>
          </template>
          <el-button v-else link type="primary" @click="openReview(row)">Ghi nhận kiểm tra</el-button>
        </template>
      </el-table-column>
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
      <p>Tham chiếu {{ selected?.reference }}. Thao tác này chỉ lưu ghi chú đối soát.</p>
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
  </ContentWrap>
</template>

<script setup lang="ts">
import { getGuestOrderShops, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { getVietQrReviews, markVietQrReviewed, type VietQrReview } from '@/api/mall/order/storeOrder/vietQrReview'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'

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
