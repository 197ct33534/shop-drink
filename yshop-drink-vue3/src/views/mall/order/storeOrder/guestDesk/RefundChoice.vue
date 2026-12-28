<template>
  <fieldset class="desk-refund" :disabled="disabled">
    <legend>Khách đã trả {{ amount }} bằng {{ paidBy === 'cash' ? 'tiền mặt' : 'chuyển khoản' }}. Quán trả lại thế nào?</legend>
    <el-radio-group v-model="choice" :disabled="disabled">
      <el-radio value="cash">Đã trả {{ amount }} tiền mặt cho khách</el-radio>
      <el-radio value="bank_transfer">Đã chuyển khoản {{ amount }} trả khách</el-radio>
      <el-radio v-if="allowLater" value="later">Chưa trả, sẽ hoàn sau</el-radio>
    </el-radio-group>
    <p class="desk-subtle">Hệ thống chỉ ghi sổ, không tự chuyển tiền. Khoản hoàn tính vào ca lúc trả tiền.</p>
  </fieldset>
</template>

<script lang="ts">
export type RefundDecision = 'cash' | 'bank_transfer' | 'later'
</script>

<script setup lang="ts">
/** Nhân viên xác nhận đã trả tiền cho khách bằng cách nào. Không chọn sẵn để tránh bấm nhầm. */
defineProps<{ amount: string; paidBy: string; allowLater?: boolean; disabled?: boolean }>()
const choice = defineModel<RefundDecision>()
</script>

<style scoped>
.desk-refund {
  margin: 0 0 var(--sd-s3);
  padding: 0;
  border: 0;
}

.desk-refund legend {
  margin-bottom: var(--sd-s2);
  padding: 0;
  font-weight: var(--sd-fw-semi);
}

.desk-refund :deep(.el-radio-group) {
  display: grid;
  justify-items: start;
}

.desk-refund :deep(.el-radio) {
  height: auto;
  min-height: 40px;
  white-space: normal;
}
</style>
