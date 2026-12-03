<template>
  <ContentWrap>
    <el-form inline @submit.prevent="refresh">
      <el-form-item label="Chi nhánh">
        <el-select v-model="shopId" placeholder="Chọn chi nhánh" class="!w-240px" :disabled="busy" @change="refresh">
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :disabled="shopId === undefined || busy">Làm mới</el-button>
      </el-form-item>
    </el-form>
    <p class="mb-4">
      Khổ tem thử 50 × 30 mm. Sau khi mở hộp thoại, kiểm tra tem thực tế rồi xác nhận kết quả.
    </p>
    <el-table v-loading="loading" :data="groups" row-key="orderId" empty-text="Chưa có tem chờ in">
      <el-table-column label="Số nhận món" prop="orderNumber" min-width="110" />
      <el-table-column label="Bàn" prop="tableLabel" min-width="110" />
      <el-table-column label="Tem từng ly" min-width="290">
        <template #default="{ row }">
          <ul class="m-0 list-none p-0">
            <li v-for="job in row.jobs" :key="job.id" class="mb-2">
              <strong>Ly {{ job.cupNumber }}/{{ job.totalCups }} · {{ job.title }}</strong>
              <div v-if="job.options.length">{{ job.options.join(' · ') }}</div>
              <div>{{ statusLabels[job.status] }} · Lần in {{ job.attempt }}</div>
              <el-button
                v-if="job.status === 'PENDING'"
                link type="primary" :disabled="busy" @click="openPrint(job, 'CLAIM')"
              >
                Mở in
              </el-button>
              <template v-if="job.status === 'UNKNOWN'">
                <el-button link type="success" :disabled="busy" @click="markPrinted(job)">
                  Xác nhận đã in
                </el-button>
                <el-button link type="warning" :disabled="busy" @click="openReason(job, 'FAIL')">
                  Báo lỗi in
                </el-button>
              </template>
              <el-button
                v-if="job.status === 'FAILED' || job.status === 'UNKNOWN'"
                link type="primary" :disabled="busy" @click="openReason(job, 'RETRY')"
              >
                In lại
              </el-button>
            </li>
          </ul>
        </template>
      </el-table-column>
    </el-table>
    <Pagination :total="total" v-model:page="pageNo" v-model:limit="pageSize" @pagination="loadQueue" />
    <el-dialog
      v-model="reasonVisible"
      :title="reasonAction === 'RETRY' ? 'In lại tem' : 'Báo lỗi in'"
      width="420px"
      @closed="clearReason"
    >
      <p v-if="reasonAction === 'RETRY'">Chỉ in lại sau khi đã kiểm tra máy và tem chưa được in.</p>
      <el-input v-model="reasonText" type="textarea" maxlength="200" placeholder="Nhập lý do" />
      <template #footer>
        <el-button @click="reasonVisible = false">Đóng</el-button>
        <el-button type="primary" :disabled="!reasonText.trim() || busy" @click="submitReason">
          {{ reasonAction === 'RETRY' ? 'Mở in lại' : 'Ghi lỗi' }}
        </el-button>
      </template>
    </el-dialog>
  </ContentWrap>
</template>

<script setup lang="ts">
import {
  getGuestLabelQueue,
  setGuestLabelState,
  type GuestLabelAction,
  type GuestLabelJob,
  type GuestLabelStatus
} from '@/api/mall/order/storeOrder/guestLabels'
import { getGuestOrderShops, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { printCupLabels } from './cupLabels'

const message = useMessage()
const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const pageNo = ref(1)
const pageSize = ref(20)
const total = ref(0)
const jobs = ref<GuestLabelJob[]>([])
const loading = ref(false)
const busy = ref(false)
const reasonVisible = ref(false)
const reasonJob = ref<GuestLabelJob>()
const reasonAction = ref<'FAIL' | 'RETRY'>('FAIL')
const reasonText = ref('')
const statusLabels: Record<GuestLabelStatus, string> = {
  PENDING: 'Chờ in',
  UNKNOWN: 'Chưa xác nhận kết quả',
  FAILED: 'Lỗi in',
  PRINTED: 'Đã xác nhận in'
}
let requestNumber = 0

interface LabelGroup {
  orderId: GuestLabelJob['orderId']
  orderNumber: GuestLabelJob['orderNumber']
  tableLabel: string
  jobs: GuestLabelJob[]
}

const groups = computed(() => {
  const orders = new Map<GuestLabelJob['orderId'], LabelGroup>()
  for (const job of jobs.value) {
    const group = orders.get(job.orderId)
    if (group) group.jobs.push(job)
    else {
      orders.set(job.orderId, {
        orderId: job.orderId,
        orderNumber: job.orderNumber,
        tableLabel: job.tableLabel,
        jobs: [job]
      })
    }
  }
  return [...orders.values()]
})

async function loadQueue() {
  const current = ++requestNumber
  if (shopId.value === undefined) return
  loading.value = true
  jobs.value = []
  try {
    const page = await getGuestLabelQueue({
      shopId: shopId.value,
      pageNo: pageNo.value,
      pageSize: pageSize.value
    })
    if (current !== requestNumber) return
    jobs.value = page.list
    total.value = page.total
  } finally {
    if (current === requestNumber) loading.value = false
  }
}

async function refresh() {
  pageNo.value = 1
  total.value = 0
  await loadQueue()
}

async function updateJob(job: GuestLabelJob, action: GuestLabelAction, reason?: string) {
  if (shopId.value === undefined) throw new Error('No shop selected')
  const state = await setGuestLabelState({
    id: job.id, shopId: shopId.value, attempt: job.attempt, action, reason
  })
  jobs.value = jobs.value.map((current) => current.id === state.id ? { ...current, ...state } : current)
}

async function openPrint(job: GuestLabelJob, action: 'CLAIM' | 'RETRY', reason?: string) {
  if (busy.value) return
  const popup = window.open('', '_blank')
  if (!popup) {
    message.warning('Cho phép cửa sổ bật lên để xem bản in tem.')
    return
  }
  popup.opener = null
  busy.value = true
  try {
    await updateJob(job, action, reason)
    const opened = await printCupLabels([job], undefined, popup)
    if (!opened) message.warning('Chưa mở được bản in. Hãy kiểm tra trước khi in lại.')
  } catch (error) {
    popup.close()
    if (error instanceof RangeError) message.error(error.message)
    await loadQueue()
  } finally {
    busy.value = false
  }
}

function clearReason() {
  reasonJob.value = undefined
  reasonText.value = ''
}

function openReason(job: GuestLabelJob, action: 'FAIL' | 'RETRY') {
  reasonJob.value = job
  reasonAction.value = action
  reasonText.value = ''
  reasonVisible.value = true
}

async function submitReason() {
  const job = reasonJob.value
  const reason = reasonText.value.trim()
  if (!job || !reason) return
  reasonVisible.value = false
  if (reasonAction.value === 'RETRY') {
    await openPrint(job, 'RETRY', reason)
  } else {
    await saveResult(job, 'FAIL', reason)
  }
}

async function markPrinted(job: GuestLabelJob) {
  try {
    await message.confirm('Chỉ xác nhận sau khi thấy tem đã in. Xác nhận tem này?')
  } catch {
    return
  }
  await saveResult(job, 'CONFIRM')
}

async function saveResult(job: GuestLabelJob, action: 'CONFIRM' | 'FAIL', reason?: string) {
  if (busy.value) return
  busy.value = true
  try {
    await updateJob(job, action, reason)
  } catch {
    await loadQueue()
  } finally {
    busy.value = false
  }
}

onMounted(async () => {
  shops.value = await getGuestOrderShops()
  if (shops.value.length === 1) {
    shopId.value = shops.value[0].id
    await loadQueue()
  }
})
</script>
