<template>
  <el-dialog
    v-model="visible"
    :title="'Giờ bán · ' + (shop?.name ?? '')"
    width="min(820px, 96vw)"
    top="5vh"
    :close-on-click-modal="false"
    :close-on-press-escape="!busy"
    :show-close="!busy"
  >
    <div v-loading="busy" class="desk-workspace hours">
      <template v-if="draft && config">
        <p>
          Áp dụng cho đơn QR tại bàn và đơn giao hàng khách tự đặt. Nhân viên vẫn bán tại quầy và xử lý đơn đã nhận bình thường.
        </p>
        <p class="hours__now" :data-tone="config.current.state === 'OPEN' ? 'done' : 'pending'">
          <strong>Khách đang thấy:</strong> {{ config.current.message ?? 'Quán đang nhận đơn.' }}
        </p>

        <section>
          <div class="hours__heading">
            <h3>Lịch trong tuần</h3>
            <el-switch v-model="draft.weeklyEnabled" active-text="Chỉ nhận đơn theo lịch tuần" :disabled="busy" />
          </div>
          <p v-if="!draft.weeklyEnabled" class="desk-subtle">
            Đang tắt lịch tuần. Khách đặt được bất cứ lúc nào khi chi nhánh còn hoạt động, trừ các ngày khai báo bên dưới.
          </p>
          <template v-else>
            <p class="desk-subtle">Giờ đóng nhỏ hơn giờ mở nghĩa là bán qua nửa đêm. Nhập 00:00 nếu đóng đúng nửa đêm.</p>
            <ul class="hours__days">
              <li v-for="day in draft.weekly" :key="day.weekday">
                <strong>{{ WEEKDAYS[day.weekday - 1] }}</strong>
                <span v-if="!day.windows.length" class="desk-subtle">Nghỉ</span>
                <HoursWindows v-model="day.windows" :label="WEEKDAYS[day.weekday - 1]" :disabled="busy" />
                <el-button v-if="day.weekday === 1 && day.windows.length" link type="primary" :disabled="busy" @click="copyToWeek(day.windows)">
                  Dùng cho cả tuần
                </el-button>
              </li>
            </ul>
          </template>
        </section>

        <section>
          <div class="hours__heading">
            <h3>Ngày nghỉ và ngày có giờ riêng</h3>
            <el-button v-if="draft.specialDays.length < MAX_SPECIAL_DAYS" :disabled="busy" @click="draft.specialDays.push({ day: '', note: '', windows: [] })">
              Thêm ngày
            </el-button>
          </div>
          <p v-if="!draft.specialDays.length" class="desk-subtle">Chưa có ngày nào. Thêm ngày lễ, Tết hoặc hôm quán đóng sớm.</p>
          <ul v-else class="hours__days">
            <li v-for="(day, index) in draft.specialDays" :key="index">
              <el-date-picker
                v-model="day.day"
                type="date"
                format="DD/MM/YYYY"
                value-format="YYYY-MM-DD"
                :clearable="false"
                placeholder="Chọn ngày"
                aria-label="Ngày nghỉ hoặc có giờ riêng"
                :disabled="busy"
              />
              <el-input v-model="day.note" class="hours__note" maxlength="120" placeholder="Lý do khách sẽ thấy, ví dụ Nghỉ Tết" aria-label="Lý do khách sẽ thấy" :disabled="busy" />
              <span v-if="!day.windows.length" class="desk-subtle">Nghỉ cả ngày</span>
              <HoursWindows v-model="day.windows" :label="day.day || 'ngày riêng'" :disabled="busy" />
              <el-button link type="danger" :disabled="busy" @click="draft.specialDays.splice(index, 1)">Xóa ngày</el-button>
            </li>
          </ul>
        </section>

        <section class="hours__preview" aria-live="polite">
          <div class="hours__heading">
            <h3>Xem trước câu khách sẽ thấy</h3>
            <el-date-picker
              v-model="previewAt"
              type="datetime"
              format="HH:mm · DD/MM/YYYY"
              value-format="YYYY-MM-DD HH:mm"
              placeholder="Lúc này"
              aria-label="Xem trước vào lúc"
              :disabled="busy"
            />
          </div>
          <p v-if="previewError" role="alert" data-tone="danger">{{ previewError }}</p>
          <p v-else-if="preview">{{ preview.message ?? 'Quán đang nhận đơn. Khách gửi đơn bình thường.' }}</p>
        </section>
        <p v-if="config.updatedAt" class="desk-subtle">
          Lưu lần cuối lúc {{ describeMoment(config.updatedAt, Date.now()) }} bởi {{ config.updatedBy ?? 'nhân viên' }}.
        </p>
      </template>
    </div>
    <template #footer>
      <div class="desk-workspace">
        <el-button :disabled="busy" @click="visible = false">Đóng</el-button>
        <el-button class="desk-primary" :loading="saving" :disabled="busy || !draft || !!missing" @click="save">Lưu giờ bán</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import '@/views/mall/order/storeOrder/guestDesk/desk.css'
import {
  getShopHours,
  previewShopHours,
  saveShopHours,
  type HoursWindow,
  type OrderingStatus,
  type ShopHoursConfig
} from '@/api/mall/store/shop/hours'
import HoursWindows from './HoursWindows.vue'
import { describeMoment, draftRequest, fullWeek, MAX_SPECIAL_DAYS, missingField, vietnamEpoch, WEEKDAYS } from './hours.mjs'

interface EditableHours {
  weeklyEnabled: boolean
  weekly: { weekday: number; windows: HoursWindow[] }[]
  specialDays: { day: string; note: string; windows: HoursWindow[] }[]
}

const message = useMessage()
const visible = ref(false)
const loading = ref(false)
const saving = ref(false)
const busy = computed(() => loading.value || saving.value)
const shop = ref<{ id: number; name: string }>()
const config = ref<ShopHoursConfig>()
const draft = ref<EditableHours>()
const previewAt = ref<string>()
const preview = ref<OrderingStatus>()
const previewError = ref('')
const missing = computed(() => (draft.value ? missingField(draft.value) : ''))

const show = (latest: ShopHoursConfig) => {
  config.value = latest
  draft.value = {
    weeklyEnabled: latest.hours.weeklyEnabled,
    weekly: fullWeek(latest.hours.weekly),
    specialDays: latest.hours.specialDays.map(({ day, note, windows }) => ({ day, note: note ?? '', windows }))
  }
}

const open = async (branch: { id: number; name: string }) => {
  if (busy.value) return
  shop.value = branch
  config.value = undefined
  draft.value = undefined
  previewAt.value = undefined
  preview.value = undefined
  previewError.value = ''
  visible.value = true
  loading.value = true
  try {
    show(await getShopHours(branch.id))
  } catch {
    // The API client reports the error.
    visible.value = false
  } finally {
    loading.value = false
  }
}
defineExpose({ open })

const copyToWeek = (windows: HoursWindow[]) => {
  draft.value?.weekly.forEach((day) => {
    day.windows = windows.map((item) => ({ ...item }))
  })
}

// Máy chủ soạn câu báo, cùng chỗ với câu khách nhận khi gửi đơn, nên xem trước luôn khớp với thực tế.
watch([draft, previewAt], (_, __, onCleanup) => {
  const branch = shop.value
  const current = draft.value
  if (!branch || !current) return
  let stale = false
  const timer = window.setTimeout(async () => {
    if (missing.value) {
      previewError.value = missing.value
      return
    }
    try {
      const status = await previewShopHours(branch.id, draftRequest(current), vietnamEpoch(previewAt.value ?? ''))
      if (stale) return
      preview.value = status
      previewError.value = ''
    } catch (error) {
      if (!stale) previewError.value = (error as Error)?.message || 'Chưa xem trước được. Kiểm tra mạng rồi thử lại.'
    }
  }, 300)
  onCleanup(() => {
    stale = true
    window.clearTimeout(timer)
  })
}, { deep: true })

const save = async () => {
  if (!shop.value || !config.value || !draft.value || busy.value || missing.value) return
  saving.value = true
  try {
    show(await saveShopHours(shop.value.id, config.value.version, draftRequest(draft.value)))
    message.success('Đã lưu giờ bán')
  } catch {
    // The API client reports the error.
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.hours {
  display: grid;
  gap: var(--sd-s4);
  min-height: 160px;
}

.hours p,
.hours h3 {
  margin: 0;
}

.hours h3 {
  font-size: var(--sd-fs-body);
  font-weight: var(--sd-fw-semi);
}

.hours section {
  display: grid;
  gap: var(--sd-s2);
}

.hours__heading {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sd-s2);
}

.hours__heading :deep(.el-switch) {
  height: 44px;
}

.hours :deep(.el-date-editor) {
  height: 44px;
}

.hours__now,
.hours__preview {
  padding: var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--desk-soft, var(--sd-brand-soft));
}

.hours__preview [data-tone='danger'] {
  color: var(--desk-status-text);
}

.hours__days {
  display: grid;
  padding: 0;
  margin: 0;
  list-style: none;
}

.hours__days li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sd-s2);
  padding: var(--sd-s2) 0;
  border-top: 1px solid var(--sd-line);
}

.hours__days li > strong {
  width: 76px;
}

.hours__days .desk-subtle {
  margin: 0;
}

.hours__note {
  flex: 1 1 220px;
}
</style>
