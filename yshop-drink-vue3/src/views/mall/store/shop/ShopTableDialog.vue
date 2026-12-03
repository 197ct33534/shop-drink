<template>
  <el-dialog
    v-model="visible"
    :title="'Bàn & QR · ' + shop?.name"
    width="min(720px, 94vw)"
    :close-on-click-modal="false"
    :show-close="!busy"
    :close-on-press-escape="!busy"
  >
    <el-form v-if="canEdit" class="table-form" inline @submit.prevent="createTable">
      <el-form-item label="Tên bàn">
        <el-input v-model="label" maxlength="40" placeholder="Ví dụ Bàn 01" :disabled="busy" />
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" type="primary" :disabled="busy || !label.trim()">
          Thêm bàn
        </el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="busy" :data="tables" row-key="id" max-height="320" empty-text="Chưa có bàn">
      <el-table-column label="Tên bàn" prop="label" min-width="120" />
      <el-table-column label="Trạng thái" min-width="105">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'info'">
            {{ row.enabled ? 'Đang bật' : 'Đã tắt' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="Thao tác" min-width="230">
        <template #default="{ row }">
          <el-button link type="primary" :disabled="busy || !row.enabled" @click="selectedId = row.id">
            Xem QR
          </el-button>
          <template v-if="canEdit">
            <el-button link :disabled="busy" @click="toggleTable(row)">
              {{ row.enabled ? 'Tắt bàn' : 'Bật bàn' }}
            </el-button>
            <el-button link type="warning" :disabled="busy" @click="rotateToken(row)">
              Đổi mã
            </el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>

    <section v-if="qrTable" class="qr-preview" aria-label="Mã QR của bàn">
      <h3>{{ qrTable.label }}</h3>
      <template v-if="qrUrl">
        <img v-if="qrImage" :src="qrImage" :alt="'Mã QR của ' + qrTable.label" width="200" height="200" />
        <label for="table-qr-url">Liên kết thực đơn</label>
        <input id="table-qr-url" class="qr-url" :value="qrUrl" readonly @focus="selectUrl" />
        <div class="qr-actions">
          <el-button @click="copyUrl">Sao chép</el-button>
          <el-button :disabled="!qrImage" @click="downloadQr">Tải ảnh PNG</el-button>
          <el-button :disabled="!qrImage" @click="printQr">In mã QR</el-button>
        </div>
      </template>
      <p v-else>Cấu hình địa chỉ thực đơn H5 để tạo liên kết cho khách.</p>
    </section>

    <template #footer>
      <el-button :disabled="busy" @click="visible = false">Đóng</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import QRCode from 'qrcode'
import { useClipboard } from '@vueuse/core'
import {
  createShopTable,
  listShopTables,
  rotateShopTableToken,
  setShopTableEnabled,
  type ShopTable
} from '@/api/mall/store/shop/table'

const props = defineProps<{ canEdit: boolean }>()
const message = useMessage()
const visible = ref(false)
const busy = ref(false)
const shop = ref<{ id: number; name: string }>()
const tables = ref<ShopTable[]>([])
const label = ref('')
const selectedId = ref<number>()
const qrImage = ref('')
const qrTable = computed(() => tables.value.find((table) => table.id === selectedId.value && table.enabled))

const qrUrl = computed(() => {
  if (!qrTable.value) return ''
  const base = import.meta.env.VITE_MALL_H5_DOMAIN?.trim() || '/h5/'
  try {
    const url = new URL(base, window.location.origin)
    if (!['http:', 'https:'].includes(url.protocol)) return ''
    url.pathname = url.pathname.replace(/\/?$/, '/')
    url.hash = '/pages/table-menu/table-menu?' + new URLSearchParams({ token: qrTable.value.token })
    return url.href
  } catch {
    return ''
  }
})

watch(qrUrl, async (url, _, onCleanup) => {
  let stale = false
  onCleanup(() => { stale = true })
  qrImage.value = ''
  if (!url) return
  try {
    const image = await QRCode.toDataURL(url, { width: 768, margin: 4 })
    if (!stale) qrImage.value = image
  } catch {
    if (!stale) message.error('Không tạo được ảnh mã QR')
  }
}, { flush: 'sync' })

const open = async (branch: { id: number; name: string }) => {
  if (busy.value) return
  shop.value = branch
  tables.value = []
  label.value = ''
  selectedId.value = undefined
  visible.value = true
  busy.value = true
  try {
    tables.value = await listShopTables(branch.id)
  } catch {
    // The API client reports the error.
    visible.value = false
  } finally {
    busy.value = false
  }
}
defineExpose({ open })

const updateTable = async (request: () => Promise<ShopTable>, statusMessage: string) => {
  if (busy.value || !props.canEdit) return
  busy.value = true
  try {
    const result = await request()
    const index = tables.value.findIndex((table) => table.id === result.id)
    if (index < 0) tables.value.push(result)
    else tables.value.splice(index, 1, result)
    if (!result.enabled && selectedId.value === result.id) selectedId.value = undefined
    message.success(statusMessage)
    return result
  } catch {
    // The API client reports the error.
  } finally {
    busy.value = false
  }
}

const createTable = async () => {
  const shopId = shop.value?.id
  const name = label.value.trim()
  if (!shopId || !name) return
  const created = await updateTable(() => createShopTable(shopId, name), 'Đã thêm bàn')
  if (!created) return
  label.value = ''
  selectedId.value = created.id
}

const confirm = async (prompt: string) => {
  try {
    await message.confirm(prompt)
    return true
  } catch {
    return false
  }
}

const toggleTable = async (table: ShopTable) => {
  if (table.enabled && !(await confirm('Tắt bàn này? Khách sẽ không mở được thực đơn từ mã QR.'))) return
  await updateTable(
    () => setShopTableEnabled(table.id, !table.enabled),
    table.enabled ? 'Đã tắt bàn' : 'Đã bật bàn'
  )
}

const rotateToken = async (table: ShopTable) => {
  if (!(await confirm('Đổi mã QR? Mã đang dán tại bàn sẽ hết hiệu lực.'))) return
  const updated = await updateTable(() => rotateShopTableToken(table.id), 'Đã đổi mã QR')
  if (updated?.enabled) selectedId.value = updated.id
}

const selectUrl = (event: FocusEvent) => (event.target as HTMLInputElement).select()
const { copy } = useClipboard({ legacy: true })
const copyUrl = async () => {
  try {
    await copy(qrUrl.value)
    message.success('Đã sao chép liên kết')
  } catch {
    message.warning('Chọn liên kết trong ô để sao chép')
  }
}

const downloadQr = () => {
  if (!qrImage.value || !qrTable.value || !shop.value) return
  const link = document.createElement('a')
  link.href = qrImage.value
  link.download = `qr-${shop.value.id}-${qrTable.value.id}.png`
  link.click()
}

const printQr = () => {
  if (!qrImage.value || !qrTable.value || !shop.value) return
  const page = window.open('', '_blank')
  if (!page) {
    message.warning('Cho phép cửa sổ bật lên hoặc tải ảnh PNG để in')
    return
  }
  page.opener = null
  const doc = page.document
  const title = doc.createElement('h1')
  title.textContent = shop.value.name + ' · ' + qrTable.value.label
  doc.title = title.textContent
  const image = doc.createElement('img')
  image.alt = 'Mã QR thực đơn'
  image.style.width = '70mm'
  image.onload = () => {
    page.focus()
    page.print()
  }
  image.src = qrImage.value
  doc.body.append(title, image)
}
</script>

<style scoped>
.table-form :deep(.el-form-item) {
  margin-bottom: 12px;
}

.qr-preview {
  display: grid;
  justify-items: center;
  gap: 8px;
  margin-top: 16px;
}

.qr-url {
  width: 100%;
  padding: 8px;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  background: var(--el-fill-color-blank);
  color: var(--el-text-color-primary);
}

.qr-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.qr-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
