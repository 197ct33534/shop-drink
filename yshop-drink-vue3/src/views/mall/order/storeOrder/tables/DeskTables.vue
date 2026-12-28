<template>
  <section class="desk-panel" aria-label="Sơ đồ bàn">
    <el-form class="desk-tools" inline @submit.prevent="loadTables">
      <el-form-item label="Chi nhánh">
        <el-select
          v-model="shopId"
          placeholder="Chọn chi nhánh"
          class="desk-branch-select"
          :loading="loadingShops"
          @change="changeShop"
        >
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="Chỉ bàn có khách">
        <el-switch v-model="occupiedOnly" />
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :disabled="shopId === undefined">Làm mới</el-button>
      </el-form-item>
      <span v-if="tables.length" class="prep-total" aria-live="polite">
        {{ occupied.length }}/{{ tables.length }} bàn có khách<template v-if="totalDue"> · còn thu {{ formatMoney(totalDue, 'VND') }}</template>
      </span>
      <p v-if="shopId !== undefined" class="desk-live">
        <span :data-tone="lost ? 'danger' : undefined">{{ liveNote }}</span>
      </p>
    </el-form>

    <ul v-if="visible.length" v-loading="loading" class="table-map" :aria-busy="loading">
      <li v-for="table in visible" :key="table.id">
        <button
          type="button"
          class="table-card"
          :class="{ 'table-card--empty': table.state === 'EMPTY' }"
          :data-tone="tableStates[table.state].tone"
          @click="open(table)"
        >
          <strong class="table-card__label">{{ table.label }}</strong>
          <span class="table-card__state">{{ tableStates[table.state].label }}{{ table.enabled ? '' : ' · đã tắt' }}</span>
          <template v-if="table.state !== 'EMPTY'">
            <span v-if="table.due !== '0'" class="table-card__due">Còn thu {{ formatMoney(table.due, 'VND') }}</span>
            <span v-if="table.oldDue !== '0'">Đơn cũ chưa thu {{ formatMoney(table.oldDue, 'VND') }}</span>
            <span v-if="!table.unpaidOrders">Đã thu đủ</span>
            <span class="table-card__meta">{{ table.orderCount }} đơn · {{ seatedTime(table.since, now) }}</span>
          </template>
        </button>
      </li>
    </ul>
    <DeskEmpty v-else :message="emptyText" />

    <TableDetail
      ref="detail"
      v-model="detailOpen"
      :shop-id="shopId"
      :table-id="openedId"
      :tables="tables"
      :can-sell="counterShops.some(({ id }) => id === shopId)"
      @changed="fetchTables(true).catch(() => undefined)"
      @sell="sell"
    />
  </section>
</template>

<script setup lang="ts">
import { getDeskTables, type DeskTable } from '@/api/mall/order/storeOrder/deskTables'
import { getGuestOrderShops, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { formatMoney } from '@/utils/formatMoney'
import { useAutoRefresh } from '../guestDesk/autoRefresh'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import TableDetail from './TableDetail.vue'
import { seatedTime, sortTables, tableStates } from './tableMap.mjs'

defineProps<{ counterShops: GuestOrderShop[] }>()
const emit = defineEmits<{ sell: [table: { shopId: number; tableId: number; label: string }] }>()

const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const tables = ref<DeskTable[]>([])
const occupiedOnly = ref(false)
const loadingShops = ref(false)
const loading = ref(false)
const now = ref(Date.now())
const detail = ref<InstanceType<typeof TableDetail>>()
const detailOpen = ref(false)
const openedId = ref<number>()
let latestRequest = 0

const occupied = computed(() => tables.value.filter(({ state }) => state !== 'EMPTY'))
const visible = computed(() => (occupiedOnly.value ? occupied.value : tables.value))
const totalDue = computed(() => tables.value.reduce((sum, { due }) => sum + Number(due), 0))
const emptyText = computed(() => {
  if (shopId.value === undefined) return 'Chọn chi nhánh để xem bàn'
  if (loading.value) return 'Đang tải bàn…'
  return tables.value.length ? 'Chưa có bàn nào có khách' : 'Chi nhánh chưa có bàn'
})

// `quiet` là lượt tự cập nhật: không che màn hình, lỗi thì giữ nguyên sơ đồ đang xem.
const fetchTables = async (quiet: boolean) => {
  const branch = shopId.value
  if (branch === undefined) return
  const request = ++latestRequest
  if (!quiet) loading.value = true
  try {
    const list = await getDeskTables(branch, quiet)
    if (request !== latestRequest) return
    tables.value = sortTables(list)
    now.value = Date.now()
    synced()
  } finally {
    // Lượt mới nhất luôn gỡ lớp che, kể cả khi nó là lượt tự cập nhật.
    if (request === latestRequest) loading.value = false
  }
}
const loadTables = () => fetchTables(false).catch(() => undefined)

const { lost, liveNote, synced } = useAutoRefresh(
  () => Promise.all([fetchTables(true), detail.value?.refresh(true)]),
  () => shopId.value === undefined || loading.value || !!detail.value?.isBusy()
)

const changeShop = () => {
  tables.value = []
  detailOpen.value = false
  return loadTables()
}
const open = (table: DeskTable) => {
  openedId.value = table.id
  detailOpen.value = true
}
const sell = (table: { tableId: number; label: string }) => {
  if (shopId.value !== undefined) emit('sell', { shopId: shopId.value, ...table })
}

onMounted(async () => {
  loadingShops.value = true
  try {
    shops.value = await getGuestOrderShops()
    if (shops.value.length === 1) {
      shopId.value = shops.value[0].id
      await loadTables()
    }
  } catch {
    // The request client reports the error.
  } finally {
    loadingShops.value = false
  }
})
</script>

<style scoped>
.table-map {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 168px), 1fr));
  gap: var(--sd-s3);
  min-height: 120px;
  padding: 0;
  margin: var(--sd-s4) 0 0;
  list-style: none;
}

@media (max-width: 600px) {
  .table-map {
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 124px), 1fr));
    gap: var(--sd-s2);
  }
}

.table-card {
  display: grid;
  align-content: start;
  gap: var(--sd-s1);
  width: 100%;
  height: 100%;
  min-height: 116px;
  padding: var(--sd-s3);
  border: 2px solid var(--desk-status);
  border-radius: var(--sd-r-md);
  background: var(--desk-soft);
  color: var(--sd-ink);
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.table-card--empty {
  border: 1px dashed var(--sd-line);
  background: var(--sd-surface);
}

.table-card__label {
  font-size: var(--sd-fs-h2);
  line-height: 1.2;
  overflow-wrap: anywhere;
}

.table-card__state {
  color: var(--desk-status-text, var(--sd-ink-2));
  font-weight: var(--sd-fw-semi);
}

.table-card__due {
  font-weight: var(--sd-fw-bold);
}

.table-card__meta {
  color: var(--sd-ink-2);
  font-size: var(--sd-fs-caption);
}
</style>
