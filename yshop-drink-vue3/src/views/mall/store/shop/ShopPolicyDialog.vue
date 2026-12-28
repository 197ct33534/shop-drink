<template>
  <el-dialog
    v-model="visible"
    :title="'Chính sách · ' + (shop?.name ?? '')"
    width="min(820px, 96vw)"
    top="5vh"
    :close-on-click-modal="false"
    :close-on-press-escape="!busy"
    :show-close="!busy"
  >
    <div v-loading="busy" class="desk-workspace policy">
      <template v-if="draft && config">
        <p class="policy__status" :data-tone="config.current ? 'done' : 'pending'">
          <template v-if="config.current">
            <strong>Đang áp dụng bản {{ config.current.revision }}</strong>, công bố {{ formatDate(new Date(config.current.publishedAt), 'HH:mm DD/MM/YYYY') }}
            bởi {{ config.current.publishedBy ?? 'nhân viên' }}. Khách phải đánh dấu đồng ý trước khi gửi đơn.
          </template>
          <template v-else>
            <strong>Chưa công bố.</strong> Khách đang đặt món mà không thấy thông tin người bán và chính sách.
          </template>
        </p>
        <p>
          Nội dung dưới đây {{ config.current ? 'là bản đang áp dụng' : 'là mẫu soạn sẵn' }}. Đọc kỹ và sửa cho đúng cách quán làm việc.
          Quán chịu trách nhiệm về nội dung đã công bố, nên nhờ kế toán hoặc luật sư xem trước.
        </p>
        <el-form label-position="top" :disabled="busy" @submit.prevent="publish">
          <div class="policy__grid">
            <el-form-item label="Tên người bán (theo đăng ký kinh doanh)" required>
              <el-input v-model="draft.sellerName" maxlength="150" />
            </el-form-item>
            <el-form-item label="Mã số thuế hoặc số đăng ký kinh doanh">
              <el-input v-model="draft.registrationNo" maxlength="60" />
            </el-form-item>
            <el-form-item label="Điện thoại nhận phản ánh" required>
              <el-input v-model="draft.phone" maxlength="20" inputmode="tel" />
            </el-form-item>
            <el-form-item label="Email">
              <el-input v-model="draft.email" maxlength="120" inputmode="email" />
            </el-form-item>
          </div>
          <el-form-item label="Địa chỉ" required>
            <el-input v-model="draft.sellerAddress" maxlength="255" />
          </el-form-item>
          <el-form-item label="Thông báo với cơ quan quản lý về trang đặt món (mã hồ sơ, ngày)">
            <el-input v-model="draft.platformNotice" maxlength="120" placeholder="Để trống nếu chưa có" />
          </el-form-item>
          <el-form-item v-for="term in TERMS" :key="term.key" :label="term.label" required>
            <el-input v-model="draft[term.key]" type="textarea" :autosize="{ minRows: 4, maxRows: 14 }" maxlength="4000" />
          </el-form-item>
        </el-form>
      </template>
    </div>
    <template #footer>
      <div class="desk-workspace policy__footer">
        <span v-if="missing" class="desk-subtle" aria-live="polite">{{ missing }}</span>
        <el-button :disabled="busy" @click="visible = false">Đóng</el-button>
        <el-button v-if="canEdit" class="desk-primary" :loading="saving" :disabled="busy || !draft || !!missing || !changed" @click="publish">
          {{ config?.current ? 'Công bố bản mới' : 'Công bố' }}
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import '@/views/mall/order/storeOrder/guestDesk/desk.css'
import {
  getShopPolicy,
  publishShopPolicy,
  type ShopPolicyConfig,
  type ShopPolicyContent
} from '@/api/mall/store/shop/policy'
import { formatDate } from '@/utils/formatTime'
import { draftPolicy, missingPolicyPart, TERMS } from './policy.mjs'

/** Bản đã công bố không sửa được. Lưu là công bố bản mới, và khách phải đồng ý lại. */
defineProps<{ canEdit: boolean }>()
const message = useMessage()
const visible = ref(false)
const loading = ref(false)
const saving = ref(false)
const busy = computed(() => loading.value || saving.value)
const shop = ref<{ id: number; name: string }>()
const config = ref<ShopPolicyConfig>()
const draft = ref<ShopPolicyContent>()
const missing = computed(() => (draft.value ? missingPolicyPart(draft.value) : ''))
const changed = computed(() => {
  const current = config.value?.current?.content
  const next = draft.value
  return !!next && (!current || (Object.keys(next) as (keyof ShopPolicyContent)[]).some((key) => (next[key] ?? '') !== (current[key] ?? '')))
})

const open = async (branch: { id: number; name: string }) => {
  if (busy.value) return
  shop.value = branch
  config.value = undefined
  draft.value = undefined
  visible.value = true
  loading.value = true
  try {
    config.value = await getShopPolicy(branch.id)
    draft.value = draftPolicy(config.value)
  } catch {
    // The API client reports the error.
    visible.value = false
  } finally {
    loading.value = false
  }
}
defineExpose({ open })

const publish = async () => {
  if (!shop.value || !config.value || !draft.value || busy.value || missing.value || !changed.value) return
  saving.value = true
  try {
    await message.confirm(
      `Khách của ${shop.value.name} sẽ thấy nội dung này ngay và phải đánh dấu đồng ý trước khi gửi đơn. Bản đã công bố không sửa được, chỉ thay bằng bản mới. Công bố?`)
    const current = await publishShopPolicy(shop.value.id, config.value.current?.revision ?? 0, draft.value)
    config.value = { ...config.value, current }
    draft.value = draftPolicy(config.value)
    message.success('Đã công bố chính sách')
  } catch {
    // Người dùng bấm hủy, hoặc API client đã báo lỗi.
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.policy {
  display: grid;
  gap: var(--sd-s3);
  min-height: 160px;
}

.policy p {
  margin: 0;
}

.policy__status {
  padding: var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--desk-soft, var(--sd-brand-soft));
}

.policy__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr));
  column-gap: var(--sd-s4);
}

.policy__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: var(--sd-s2);
}

.policy__footer .el-button {
  margin: 0;
}
</style>
