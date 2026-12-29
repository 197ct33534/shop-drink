<script setup lang="ts">
import DrinkCup from '@/components/DrinkCup/index.vue'
import type { GuestDeskOrder, GuestPreparationStatus } from '@/api/mall/order/storeOrder/guest'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import DeskBadge from './DeskBadge.vue'
import DeskEmpty from './DeskEmpty.vue'
import { cupsLeft } from '../refund/partialRefund.mjs'
import { movedFrom, paymentLabel, paymentTone, preparationTone } from './status'

const props = defineProps<{
  orders: GuestDeskOrder[]
  newIds: ReadonlySet<number>
  preparation: Record<GuestPreparationStatus, { label: string; action?: string }>
  canPrepare: boolean
  preparingId?: number
  loading: boolean
}>()
defineEmits<{ advance: [order: GuestDeskOrder] }>()

const activeLanes = ['PENDING', 'PREPARING', 'READY'] as const
const columns = computed(() => {
  const extraLanes = (['COMPLETED', 'CANCELED'] as const).filter((status) =>
    props.orders.some((order) => order.preparationStatus === status)
  )
  return [...activeLanes, ...extraLanes].map((status) => ({
    status,
    orders: props.orders.filter((order) => order.preparationStatus === status)
  }))
})

const now = ref(Date.now())
let clock: ReturnType<typeof setInterval>
onMounted(() => {
  clock = setInterval(() => (now.value = Date.now()), 1000)
})
onUnmounted(() => clearInterval(clock))

const age = (order: GuestDeskOrder) => {
  if (!order.createTime) return { label: 'Chưa rõ giờ', tone: undefined }
  const minutes = Math.max(0, Math.floor((now.value - new Date(order.createTime).getTime()) / 60000))
  if (!Number.isFinite(minutes)) return { label: 'Chưa rõ giờ', tone: undefined }
  if (minutes >= 10) return { label: `${minutes} phút · Quá giờ`, tone: 'danger' }
  if (minutes >= 5) return { label: `${minutes} phút`, tone: 'pending' }
  return { label: minutes ? `${minutes} phút` : 'Dưới 1 phút', tone: undefined }
}
</script>

<template>
  <div class="prep-board">
    <section v-for="column in columns" :key="column.status" class="prep-lane">
      <header class="prep-lane__header" :data-tone="preparationTone[column.status]">
        <h2 :id="`prep-lane-${column.status}`">{{ preparation[column.status].label }}</h2>
        <span class="prep-lane__count" :aria-label="`${column.orders.length} đơn`">
          {{ column.orders.length }}
        </span>
      </header>
      <div
        class="prep-lane__body"
        role="region"
        :aria-labelledby="`prep-lane-${column.status}`"
        :tabindex="column.orders.length ? 0 : undefined"
      >
        <DeskEmpty v-if="!column.orders.length" compact message="Chưa có đơn" />
        <article
          v-for="order in column.orders"
          :key="order.id"
          class="prep-order"
          :class="{ 'prep-order--new': newIds.has(order.id) }"
        >
          <header class="prep-order__header">
            <h3 class="desk-table-badge" :title="movedFrom(order) || undefined">{{ order.tableLabel }}</h3>
            <div class="prep-order__meta">
              <strong :title="`Mã đơn ${order.orderId}`">
                #{{ order.numberId || order.orderId.slice(-6) }}
              </strong>
              <span :data-tone="age(order).tone" :title="formatDate(order.createTime, 'HH:mm · DD/MM/YYYY')">
                {{ age(order).label }}
              </span>
            </div>
          </header>
          <ul v-if="order.items?.length" class="prep-items">
            <li v-for="(item, index) in order.items" :key="index" class="desk-drink-row">
              <DrinkCup :name="item.title" :size="40" />
              <div>
                <strong v-if="cupsLeft(item)" class="desk-drink-title">{{ cupsLeft(item) }} × {{ item.title }}</strong>
                <strong v-else class="desk-drink-title prep-returned">{{ item.title }}</strong>
                <p v-if="item.returned" class="desk-note"><strong>Đã hoàn {{ item.returned }} ly</strong> · không pha</p>
                <ul v-if="item.options.length" class="desk-options">
                  <li v-for="(option, optionIndex) in item.options" :key="optionIndex">{{ option }}</li>
                </ul>
                <p v-if="item.note" class="desk-note"><strong>Ghi chú</strong> · {{ item.note }}</p>
              </div>
            </li>
          </ul>
          <footer class="prep-order__footer">
            <div class="prep-order__summary">
              <DeskBadge :tone="paymentTone[order.paymentStatus]">
                {{ paymentLabel(order) }}
              </DeskBadge>
              <strong>{{ formatMoney(order.total, order.currency ?? null) }}</strong>
            </div>
            <el-button
              v-if="canPrepare && preparation[order.preparationStatus].action"
              class="prep-order__action"
              :class="{
                'desk-cta': order.preparationStatus === 'PENDING',
                'desk-primary': order.preparationStatus === 'PREPARING'
              }"
              :loading="preparingId === order.id"
              :disabled="loading || preparingId !== undefined"
              @click="$emit('advance', order)"
            >
              {{ preparation[order.preparationStatus].action }}
            </el-button>
          </footer>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped>
.prep-returned {
  text-decoration: line-through;
}
</style>
