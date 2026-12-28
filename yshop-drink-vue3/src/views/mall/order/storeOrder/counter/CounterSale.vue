<template>
  <section class="desk-panel counter" aria-label="Bán tại quầy">
    <div class="counter__tools">
      <el-select
        v-if="shops.length > 1"
        v-model="shopId"
        aria-label="Chi nhánh"
        class="counter__shop"
        :disabled="sending"
      >
        <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
      </el-select>
      <el-input
        v-model="search"
        class="counter__search"
        clearable
        placeholder="Tìm món, không cần gõ dấu"
        aria-label="Tìm món"
      />
      <el-button :loading="loadingMenu" @click="loadMenu()">Cập nhật thực đơn</el-button>
    </div>

    <OrderingPause v-if="canCollect" :shop-id="shopId" />
    <p v-if="shiftMissing" class="counter__shift" role="status">
      Chưa mở ca. Tiền thu lúc này sẽ không nằm trong ca nào.
      <el-button link type="primary" @click="$emit('openShift')">Mở ca</el-button>
    </p>

    <div class="counter__body">
      <div class="counter__menu" :aria-busy="loadingMenu">
        <div v-if="menu" class="counter__categories" role="group" aria-label="Nhóm món">
          <button type="button" class="counter-chip" :aria-pressed="!categoryId && !search" @click="pickCategory()">Tất cả</button>
          <button
            v-for="category in menu.categories"
            :key="category.id"
            type="button"
            class="counter-chip"
            :aria-pressed="categoryId === category.id && !search"
            @click="pickCategory(category.id)"
          >
            {{ category.name }}
          </button>
        </div>
        <p v-if="menuError" class="counter__alert" role="alert">{{ menuError }}</p>
        <ul v-if="visibleItems.length" class="counter__grid">
          <li v-for="item in visibleItems" :key="item.id">
            <button type="button" class="counter-card" :disabled="!inStock(item) || locked" @click="pick(item)">
              <img
                v-if="hasPhoto(item)"
                :src="item.image"
                alt=""
                loading="lazy"
                width="72"
                height="72"
                @error="brokenPhotos.add(item.image)"
              />
              <DrinkCup v-else :name="item.name" :size="72" />
              <strong>{{ item.name }}</strong>
              <span>{{ inStock(item) ? priceLabel(item) : 'Hết hàng' }}</span>
              <span v-if="cupsOf(item)" class="counter-card__count" :aria-label="`${cupsOf(item)} ly trong giỏ`">
                {{ cupsOf(item) }}
              </span>
            </button>
          </li>
        </ul>
        <DeskEmpty v-else :message="loadingMenu ? 'Đang tải thực đơn…' : search ? 'Không tìm thấy món' : 'Chưa có món để bán'" />
      </div>

      <aside ref="cartPanel" class="counter__cart" aria-label="Giỏ hàng">
        <template v-if="opened">
          <h2 ref="openedTitle" tabindex="-1">{{ justCreated ? 'Đã gửi pha chế' : 'Đơn tại quầy' }}</h2>
          <p class="counter__number">#{{ opened.numberId }}</p>
          <p>{{ opened.serviceMode === 'PICKUP' ? 'Mang đi' : opened.tableLabel }} · <strong>{{ formatMoney(opened.total, opened.currency) }}</strong></p>
          <p class="desk-subtle">Mã đơn {{ opened.orderId }}</p>
          <DeskBadge :tone="paymentTone[opened.paymentStatus]">{{ paymentLabel(opened) }}</DeskBadge>
          <p v-if="opened.paymentStatus === 'PARTIALLY_PAID'">Còn phải thu <strong>{{ formatMoney(due ?? '0', 'VND') }}</strong></p>
          <div class="counter__actions">
            <template v-if="canCollect && due">
              <el-button class="desk-cta" :disabled="collecting" @click="cashDialog = true">Thu tiền mặt</el-button>
              <el-button :loading="collecting" @click="collectTransfer">Đã nhận chuyển khoản</el-button>
            </template>
            <PrintSlipButton v-if="canCollect" class="counter__print" :order-id="opened.id" :shop-id="opened.shopId" />
            <el-button class="desk-primary" :disabled="collecting" @click="closeOrder">
              {{ cart.lines.length ? 'Quay lại giỏ hàng' : 'Tạo đơn tiếp theo' }}
            </el-button>
          </div>
        </template>

        <template v-else>
          <h2>Giỏ hàng<template v-if="cups"> · {{ cups }} ly</template></h2>
          <div class="counter__modes" role="group" aria-label="Cách phục vụ">
            <button
              v-for="mode in modes"
              :key="mode.value"
              type="button"
              class="counter-chip"
              :aria-pressed="cart.serviceMode === mode.value"
              :disabled="locked"
              @click="cart.serviceMode = mode.value"
            >
              {{ mode.label }}
            </button>
          </div>
          <el-select
            v-if="cart.serviceMode === 'DINE_IN'"
            v-model="cart.tableId"
            filterable
            placeholder="Chọn bàn"
            aria-label="Chọn bàn"
            class="counter__table"
            :disabled="locked"
          >
            <el-option v-for="table in tables" :key="table.id" :label="table.label" :value="table.id" />
          </el-select>

          <ul v-if="cart.lines.length" class="counter__lines">
            <li v-for="line in cart.lines" :key="lineKey(line)">
              <button type="button" class="counter__line" :disabled="locked || !itemOf(line)" @click="edit(line)">
                <strong>{{ line.name }}</strong>
                <span v-if="line.options.length" class="desk-subtle">{{ line.options.join(' · ') }}</span>
                <span v-if="line.note" class="desk-note">{{ line.note }}</span>
              </button>
              <strong class="counter__amount">{{ formatMoney(line.price * line.quantity, 'VND') }}</strong>
              <div class="counter__stepper">
                <button
                  type="button"
                  :aria-label="line.quantity > 1 ? `Bớt một ly ${line.name}` : `Bỏ ${line.name} khỏi giỏ`"
                  :disabled="locked"
                  @click="changeQuantity(line, -1)"
                >
                  {{ line.quantity > 1 ? '−' : '×' }}
                </button>
                <span aria-live="polite">{{ line.quantity }}</span>
                <button
                  type="button"
                  :aria-label="`Thêm một ly ${line.name}`"
                  :disabled="locked || !canAdd(line)"
                  @click="changeQuantity(line, 1)"
                >
                  +
                </button>
              </div>
            </li>
          </ul>
          <DeskEmpty v-else compact message="Chọn món bên trái để bắt đầu" />

          <div v-if="uncertain" class="counter__alert" role="alert">
            <strong>Chưa rõ quầy đã nhận đơn này chưa.</strong>
            Giỏ hàng được giữ nguyên. Bấm <strong>Gửi lại</strong> khi có mạng, hệ thống không tạo trùng đơn.
          </div>
          <p v-else-if="cartError" class="counter__alert" role="alert">{{ cartError }}</p>

          <p class="counter__total"><span>Tổng tiền</span><strong>{{ formatMoney(total, 'VND') }}</strong></p>
          <div class="counter__actions">
            <el-button class="desk-cta" :loading="sending" :disabled="!uncertain && !ready" @click="send">
              {{ uncertain ? 'Gửi lại' : 'Gửi pha chế' }}
            </el-button>
            <el-button v-if="cart.lines.length" text :disabled="sending" @click="discard">Bỏ giỏ hàng</el-button>
          </div>
          <p v-if="cart.lines.length && !ready && !uncertain && !sending" class="desk-subtle">Chọn bàn trước khi gửi.</p>

          <template v-if="recent.length">
            <h3>Đơn quầy gần đây</h3>
            <ul class="counter__recent">
              <li v-for="order in recent" :key="order.id">
                <button type="button" :disabled="sending" @click="openOrder(order)">
                  <span>#{{ order.numberId }} · {{ order.serviceMode === 'PICKUP' ? 'Mang đi' : order.tableLabel }}</span>
                  <span>{{ formatMoney(order.total, order.currency) }}</span>
                  <DeskBadge :tone="paymentTone[order.paymentStatus]">{{ paymentLabel(order) }}</DeskBadge>
                </button>
              </li>
            </ul>
          </template>
        </template>
      </aside>
    </div>

    <button v-if="!opened && cups" type="button" class="counter__bar" @click="showCart">
      <span>Xem giỏ · {{ cups }} ly</span><strong>{{ formatMoney(total, 'VND') }}</strong>
    </button>

    <CounterItemDialog v-model="itemDialog" :item="activeItem" :line="activeLine" :lines="cart.lines" @save="saveLine" />
    <CollectCashDialog v-model="cashDialog" :order="opened" :save="saveCash" />
    <el-dialog
      v-model="priceDialog"
      title="Giá vừa thay đổi"
      width="min(460px, 94vw)"
      :close-on-click-modal="false"
    >
      <template v-if="repriced">
        <ul class="counter__changes">
          <li v-for="change in priceChanges" :key="change.key">
            {{ change.name }}: {{ formatMoney(change.before, 'VND') }} → <strong>{{ formatMoney(change.after, 'VND') }}</strong>
          </li>
        </ul>
        <p class="counter__total"><span>Tổng cũ</span><s>{{ formatMoney(total, 'VND') }}</s></p>
        <p class="counter__total"><span>Tổng mới</span><strong>{{ formatMoney(cartTotal(repriced), 'VND') }}</strong></p>
      </template>
      <template #footer>
        <el-button @click="acceptPrice(false)">Xem lại giỏ</el-button>
        <el-button type="primary" @click="acceptPrice(true)">Khách đồng ý, gửi pha chế</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import {
  createCounterOrder,
  getCounterMenu,
  quoteCounterOrder,
  type CounterItem,
  type CounterMenu,
  type ServiceMode
} from '@/api/mall/order/storeOrder/counter'
import {
  confirmGuestCash,
  confirmGuestTransfer,
  getGuestOrderHistory,
  getGuestOrderTables,
  type GuestDeskOrder,
  type GuestOrderShop,
  type GuestOrderTable
} from '@/api/mall/order/storeOrder/guest'
import { getCurrentShift } from '@/api/mall/order/storeOrder/cashShift'
import DrinkCup from '@/components/DrinkCup/index.vue'
import { normalizeDrinkName } from '@/utils/drinkVisual'
import { formatMoney, normalizeVndAmount } from '@/utils/formatMoney'
import { checkPermi } from '@/utils/permission'
import CollectCashDialog, { type PayableOrder } from '../guestDesk/CollectCashDialog.vue'
import DeskBadge from '../guestDesk/DeskBadge.vue'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import OrderingPause from '../guestDesk/OrderingPause.vue'
import { amountDue, owes, paymentLabel, paymentTone, transferPrompt } from '../guestDesk/status'
import PrintSlipButton from '../slip/PrintSlipButton.vue'
import CounterItemDialog from './CounterItemDialog.vue'
import {
  applyQuote, cartTotal, cupCount, findVariant, initialChoices, lineKey, MAX_LINES, MAX_QUANTITY, newRequestId,
  orderItems, putLine, quantityElsewhere, sendOutcome, type CartLine
} from './cart.mjs'
import { useCounterCart } from './useCounterCart'

type OpenedOrder = PayableOrder & Pick<GuestDeskOrder, 'paymentStatus' | 'paymentMethod'>

const props = defineProps<{
  shops: GuestOrderShop[]
  /** Bàn được chọn sẵn khi mở từ sơ đồ bàn. */
  startAt?: { shopId: number; tableId: number; label: string }
}>()
const emit = defineEmits<{ openShift: []; started: [] }>()
const message = useMessage()
const canCollect = checkPermi(['order:store-order:guest-cash'])
const modes: { value: ServiceMode; label: string }[] = [
  { value: 'PICKUP', label: 'Mang đi' },
  { value: 'DINE_IN', label: 'Tại bàn' }
]

const shopId = ref<number | undefined>(props.startAt?.shopId ?? props.shops[0]?.id)
const { cart, reset } = useCounterCart(shopId)
if (props.startAt) {
  if (cart.value.lines.length || cart.value.pending) {
    // Giỏ dở có thể là của khách khác, nên không tự đổi bàn.
    message.warning(`Giỏ hàng đang có món chưa gửi. Gửi hoặc bỏ giỏ này trước khi tạo đơn cho ${props.startAt.label}.`)
  } else {
    cart.value.serviceMode = 'DINE_IN'
    cart.value.tableId = props.startAt.tableId
  }
  emit('started')
}

// ---- Thực đơn
const menu = shallowRef<CounterMenu>()
const tables = ref<GuestOrderTable[]>([])
const loadingMenu = ref(false)
const menuError = ref('')
const search = ref('')
const categoryId = ref<number>()
const brokenPhotos = reactive(new Set<string>())
let menuRequest = 0

const items = computed(() => menu.value?.categories.flatMap((category) => category.items) ?? [])
const itemsById = computed(() => new Map(items.value.map((item) => [item.id, item])))
const visibleItems = computed(() => {
  const words = normalizeDrinkName(search.value).split(/\s+/).filter(Boolean)
  if (words.length) {
    return items.value.filter((item) => {
      const name = normalizeDrinkName(item.name)
      return words.every((word) => name.includes(word))
    })
  }
  return categoryId.value
    ? menu.value?.categories.find((category) => category.id === categoryId.value)?.items ?? []
    : items.value
})

const pickCategory = (id?: number) => {
  categoryId.value = id
  search.value = ''
}
const hasPhoto = (item: CounterItem) =>
  !!item.image && !item.image.includes('placeholder') && !brokenPhotos.has(item.image)
const inStock = (item: CounterItem) => item.variants.some(({ stock }) => stock > 0)
const priceLabel = (item: CounterItem) => {
  const prices = item.variants.map(({ price }) => Number(price))
  const lowest = Math.min(...prices)
  return (Math.max(...prices) > lowest ? 'Từ ' : '') + formatMoney(lowest, 'VND')
}

const loadMenu = async () => {
  const branch = shopId.value
  if (branch === undefined) return
  const request = ++menuRequest
  loadingMenu.value = true
  menuError.value = ''
  try {
    const [latest, allTables] = await Promise.all([getCounterMenu(branch), getGuestOrderTables(branch)])
    if (request !== menuRequest) return
    menu.value = latest
    tables.value = allTables.filter(({ enabled }) => enabled)
    if (!cart.value.pending && cart.value.tableId && !tables.value.some(({ id }) => id === cart.value.tableId)) {
      cart.value.tableId = undefined
    }
  } catch (error) {
    if (request !== menuRequest) return
    // Thực đơn đã tải vẫn dùng tiếp được khi mất mạng. Máy chủ kiểm tra lại giá và tồn khi gửi đơn.
    const reason = (error as { code?: unknown })?.code
    menuError.value = typeof reason === 'number'
      ? (error as Error).message
      : menu.value ? 'Mất kết nối. Đang dùng thực đơn đã tải trước đó.' : 'Chưa tải được thực đơn. Kiểm tra mạng rồi bấm Cập nhật thực đơn.'
  } finally {
    if (request === menuRequest) loadingMenu.value = false
  }
}

// ---- Giỏ hàng
const itemDialog = ref(false)
const activeItem = shallowRef<CounterItem>()
const activeLine = ref<CartLine>()
const cartError = ref('')
const sending = ref(false)
const total = computed(() => cartTotal(cart.value.lines))
const cups = computed(() => cupCount(cart.value.lines))
// Có yêu cầu đã gửi mà không phải đang chờ trả lời, kể cả sau khi tải lại trang.
const uncertain = computed(() => !!cart.value.pending && !sending.value)
const locked = computed(() => sending.value || !!cart.value.pending)
const ready = computed(() =>
  !locked.value && cart.value.lines.length > 0 && (cart.value.serviceMode === 'PICKUP' || !!cart.value.tableId))

const cupsOf = (item: CounterItem) => cupCount(cart.value.lines.filter((line) => line.productId === item.id))
const itemOf = (line: CartLine) => itemsById.value.get(line.productId)
const canAdd = (line: CartLine) => {
  const stock = itemOf(line)?.variants.find(({ sku }) => sku === line.sku)?.stock ?? 0
  return quantityElsewhere(cart.value.lines, line.productId, line.sku) < Math.min(stock, MAX_QUANTITY)
}

const pick = (item: CounterItem) => {
  if (locked.value) return
  closeOrder()
  cartError.value = ''
  const variant = findVariant(item, initialChoices(item))
  // Món không phải chọn gì thì thêm ngay một ly. Bấm vào dòng trong giỏ để ghi chú.
  if (variant && !item.groups.length) {
    const line: CartLine = { productId: item.id, sku: variant.sku, name: item.name, choices: [], options: [], price: Number(variant.price), quantity: 1, note: '' }
    const twin = cart.value.lines.some((other) => lineKey(other) === lineKey(line))
    if (!canAdd(line)) cartError.value = `Món ${item.name} chỉ còn ${variant.stock} ly và đã nằm trong giỏ.`
    else if (!twin && cart.value.lines.length >= MAX_LINES) cartError.value = `Giỏ đã đủ ${MAX_LINES} dòng.`
    else cart.value.lines = putLine(cart.value.lines, line)
    return
  }
  activeItem.value = item
  activeLine.value = undefined
  itemDialog.value = true
}
const edit = (line: CartLine) => {
  activeItem.value = itemOf(line)
  if (locked.value || !activeItem.value) return
  activeLine.value = line
  itemDialog.value = true
}
const saveLine = (line: CartLine) => {
  if (locked.value) return
  cartError.value = ''
  cart.value.lines = putLine(cart.value.lines, line, activeLine.value && lineKey(activeLine.value))
}
const changeQuantity = (line: CartLine, step: number) => {
  if (locked.value || (step > 0 && !canAdd(line))) return
  cartError.value = ''
  cart.value.lines = line.quantity + step > 0
    ? cart.value.lines.map((other) => (other === line ? { ...line, quantity: line.quantity + step } : other))
    : cart.value.lines.filter((other) => other !== line)
}
const discard = async () => {
  try {
    await message.confirm(uncertain.value
      ? 'Chưa rõ đơn này đã được nhận chưa. Xem Đơn quầy gần đây trước khi bỏ, vì quầy pha chế có thể đang làm. Vẫn bỏ giỏ?'
      : 'Bỏ toàn bộ món trong giỏ?')
  } catch {
    return
  }
  cartError.value = ''
  reset()
}

// ---- Gửi đơn
const priceDialog = ref(false)
const repriced = ref<CartLine[]>()
const priceChanges = computed(() => cart.value.lines.flatMap((line, index) => {
  const after = repriced.value?.[index]?.price
  return after === undefined || after === line.price ? []
    : [{ key: lineKey(line), name: line.name, before: line.price, after }]
}))

const send = async () => {
  if (sending.value || shopId.value === undefined || (!cart.value.pending && !ready.value)) return
  const branch = shopId.value
  const uncertainBefore = !!cart.value.pending
  const { serviceMode, tableId, lines, requestId } = cart.value
  const request = cart.value.pending ?? {
    shopId: branch,
    serviceMode,
    ...(serviceMode === 'DINE_IN' ? { tableId } : {}),
    items: orderItems(lines),
    requestId,
    expectedTotal: String(total.value)
  }
  cartError.value = ''
  sending.value = true
  cart.value.pending = request
  try {
    const order = await createCounterOrder(request)
    reset()
    openOrder({ ...order, paymentMethod: 'cash' }, true)
    void loadMenu()
  } catch (error) {
    const outcome = sendOutcome(error, uncertainBefore)
    if (outcome === 'unknown') return
    cart.value.pending = undefined
    if (outcome === 'price') await reprice()
    else if (outcome === 'conflict') await startOver()
    else {
      cartError.value = (error as Error).message
      void loadMenu()
    }
  } finally {
    sending.value = false
    void loadRecent()
    void checkShift()
  }
}

const reprice = async () => {
  const { serviceMode, tableId, lines } = cart.value
  try {
    const quote = await quoteCounterOrder({
      shopId: shopId.value!,
      serviceMode,
      ...(serviceMode === 'DINE_IN' ? { tableId } : {}),
      items: orderItems(lines)
    })
    const latest = applyQuote(lines, quote)
    if (!latest) throw new Error('Giá vừa thay đổi. Bấm Gửi pha chế để kiểm tra lại.')
    repriced.value = latest
    priceDialog.value = true
  } catch (error) {
    cartError.value = typeof (error as { code?: unknown })?.code === 'string'
      ? 'Giá vừa thay đổi nhưng chưa tải được giá mới. Kiểm tra mạng rồi gửi lại.'
      : (error as Error).message
  }
  void loadMenu()
}
const acceptPrice = (agreed: boolean) => {
  if (repriced.value) cart.value.lines = repriced.value
  repriced.value = undefined
  priceDialog.value = false
  if (agreed) void send()
}

// Mã của giỏ này đã ra một đơn khác nội dung: lần gửi trước tới máy chủ muộn hơn lúc thu ngân sửa giỏ.
const startOver = async () => {
  try {
    await message.confirm('Giỏ hàng này đã được nhận trước đó với nội dung khác. Kiểm tra Đơn quầy gần đây. Vẫn tạo thêm một đơn mới từ giỏ đang có?')
    cart.value.requestId = newRequestId()
    cartError.value = 'Bấm Gửi pha chế để tạo thêm đơn mới.'
  } catch {
    cartError.value = 'Đơn trước đã được nhận. Kiểm tra Đơn quầy gần đây, hoặc bỏ giỏ hàng này.'
  }
}

// ---- Nhắc mở ca
const shiftMissing = ref(false)
const checkShift = async () => {
  const branch = shopId.value
  if (!canCollect || branch === undefined) return
  try {
    const { shift } = await getCurrentShift(branch, true)
    if (branch === shopId.value) shiftMissing.value = !shift
  } catch {
    // Chỉ là lời nhắc, lần sau kiểm tra lại.
  }
}

// ---- Đơn đã tạo
const opened = ref<OpenedOrder>()
const justCreated = ref(false)
const recent = ref<GuestDeskOrder[]>([])
const cashDialog = ref(false)
const collecting = ref(false)
const cartPanel = ref<HTMLElement>()
const openedTitle = ref<HTMLElement>()
const due = computed(() => {
  const amount = opened.value && owes(opened.value) ? normalizeVndAmount(amountDue(opened.value)) : undefined
  return amount === '0' ? undefined : amount
})

const showCart = () => cartPanel.value?.scrollIntoView({ block: 'start', behavior: 'smooth' })
const openOrder = (order: OpenedOrder, created = false) => {
  opened.value = order
  justCreated.value = created
  void nextTick(() => {
    openedTitle.value?.focus({ preventScroll: true })
    if (created) cartPanel.value?.scrollIntoView({ block: 'nearest' })
  })
}
const closeOrder = () => {
  opened.value = undefined
}

const loadRecent = async () => {
  const branch = shopId.value
  if (branch === undefined) return
  try {
    const { list } = await getGuestOrderHistory({ shopId: branch, source: 'COUNTER', pageNo: 1, pageSize: 5 }, true)
    if (branch !== shopId.value) return
    recent.value = list
    // Người khác có thể vừa thu hoặc hủy đơn đang mở.
    const latest = list.find(({ id }) => id === opened.value?.id)
    if (latest) opened.value = latest
  } catch {
    // Danh sách phụ, lần tải sau sẽ cập nhật.
  }
}

const saveCash = async (tendered: string) => {
  const order = opened.value
  if (!order || !due.value || collecting.value) return undefined
  collecting.value = true
  try {
    const result = await confirmGuestCash(order.id, order.shopId, due.value, tendered)
    opened.value = { ...order, paymentStatus: 'PAID', paymentMethod: 'cash' }
    return result
  } finally {
    collecting.value = false
    void loadRecent()
  }
}
const collectTransfer = async () => {
  const order = opened.value
  const amount = due.value
  if (!order || !amount || collecting.value) return
  collecting.value = true
  try {
    await message.confirm(transferPrompt(formatMoney(amount, 'VND'), order.orderId))
    await confirmGuestTransfer(order.id, order.shopId, amount)
    opened.value = { ...order, paymentStatus: 'PAID', paymentMethod: 'bank_transfer' }
    message.success('Đã ghi nhận chuyển khoản')
  } catch {
    // Thu ngân bấm hủy, hoặc API client đã báo lỗi.
  } finally {
    collecting.value = false
    void loadRecent()
  }
}

watch(shopId, () => {
  menu.value = undefined
  recent.value = []
  tables.value = []
  categoryId.value = undefined
  cartError.value = ''
  closeOrder()
  shiftMissing.value = false
  void loadMenu()
  void loadRecent()
  void checkShift()
}, { immediate: true })
</script>

<style scoped>
.counter {
  container-type: inline-size;
  display: block;
}

.counter ul {
  margin: 0;
  padding: 0;
  list-style: none;
}

.counter__tools {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sd-s2);
  margin-bottom: var(--sd-s3);
}

.counter__shift {
  margin: 0 0 var(--sd-s3);
  padding: var(--sd-s2) var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--sd-pending-soft);
}

.counter__print,
.counter__print :deep(.el-button) {
  width: 100%;
}

.counter__shop {
  width: 220px;
}

.counter__search {
  flex: 1 1 220px;
  width: auto;
}

.counter__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  align-items: start;
  gap: var(--sd-s5);
}

.counter__categories,
.counter__modes {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sd-s2);
  margin-bottom: var(--sd-s3);
}

.counter__modes .counter-chip {
  flex: 1;
}

.counter__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(148px, 1fr));
  gap: var(--sd-s3);
}

.counter-card {
  position: relative;
  display: grid;
  justify-items: center;
  align-content: start;
  gap: var(--sd-s1);
  width: 100%;
  height: 100%;
  min-height: 150px;
  padding: var(--sd-s3);
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-md);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font: inherit;
  text-align: center;
  cursor: pointer;
}

.counter-card:hover:not(:disabled) {
  border-color: var(--sd-brand);
}

.counter-card:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.counter-card img {
  border-radius: var(--sd-r-md);
  object-fit: cover;
}

.counter-card strong {
  overflow-wrap: anywhere;
}

.counter-card__count {
  position: absolute;
  top: var(--sd-s2);
  right: var(--sd-s2);
  min-width: 28px;
  padding: 2px 6px;
  border-radius: var(--sd-r-pill);
  background: var(--sd-brand);
  color: var(--sd-surface);
  font-weight: var(--sd-fw-bold);
}

.counter__cart {
  position: sticky;
  top: 0;
  display: grid;
  gap: var(--sd-s2);
  min-width: 0;
  padding: var(--sd-s4);
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-md);
  scroll-margin-top: var(--sd-s3);
}

.counter__cart > * {
  margin: 0;
}

.counter__cart h2 {
  outline: none;
}

.counter__table {
  width: 100%;
}

.counter__lines {
  max-height: 42vh;
  overflow-y: auto;
}

.counter__lines li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: start;
  gap: var(--sd-s1) var(--sd-s2);
  padding: var(--sd-s2) 0;
  border-bottom: 1px solid var(--sd-line);
}

.counter__line {
  display: grid;
  grid-row: span 2;
  min-height: 44px;
  padding: 0;
  border: 0;
  background: none;
  color: inherit;
  font: inherit;
  text-align: left;
  overflow-wrap: anywhere;
  cursor: pointer;
}

.counter__line:disabled {
  cursor: default;
}

.counter__amount {
  text-align: right;
  white-space: nowrap;
}

.counter__stepper {
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.counter__stepper span {
  min-width: 32px;
  text-align: center;
  font-weight: var(--sd-fw-bold);
}

.counter__stepper button {
  width: 44px;
  height: 44px;
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-sm);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font-size: 20px;
  cursor: pointer;
}

.counter__stepper button:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.counter__total {
  display: flex;
  justify-content: space-between;
  font-size: var(--sd-fs-h2);
}

.counter__number {
  font-size: var(--sd-fs-display);
  font-weight: var(--sd-fw-bold);
  line-height: 1.1;
}

.counter__actions {
  display: grid;
  gap: var(--sd-s2);
}

.counter__actions .el-button {
  width: 100%;
  min-height: 52px;
  margin: 0;
}

.counter__alert {
  padding: var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--sd-danger-soft);
  color: var(--sd-ink);
}

.counter__menu .counter__alert {
  margin: 0 0 var(--sd-s3);
}

.counter__recent button {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  align-items: center;
  gap: var(--sd-s2);
  width: 100%;
  min-height: 44px;
  padding: 0;
  border: 0;
  background: none;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.counter__changes li {
  padding: var(--sd-s1) 0;
}

.counter__bar {
  display: none;
}

@container (max-width: 860px) {
  .counter__body {
    grid-template-columns: minmax(0, 1fr) 300px;
    gap: var(--sd-s3);
  }

  .counter__grid {
    grid-template-columns: repeat(auto-fill, minmax(124px, 1fr));
  }

  .counter__recent button {
    grid-template-columns: minmax(0, 1fr) auto;
  }
}

@container (max-width: 620px) {
  .counter__body {
    grid-template-columns: minmax(0, 1fr);
  }

  .counter__cart {
    position: static;
  }

  .counter__lines {
    max-height: none;
  }

  .counter__bar {
    position: sticky;
    bottom: var(--sd-s2);
    z-index: 2;
    display: flex;
    justify-content: space-between;
    width: 100%;
    min-height: 52px;
    margin-top: var(--sd-s3);
    padding: var(--sd-s3) var(--sd-s4);
    border: 0;
    border-radius: var(--sd-r-md);
    background: var(--sd-ink);
    color: var(--sd-surface);
    font: inherit;
    box-shadow: var(--sd-shadow-bar);
    cursor: pointer;
  }
}
</style>
