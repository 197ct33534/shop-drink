<template>
  <el-form ref="formRef" :model="formData" :rules="rules" label-width="120px">
    <el-row>
      <el-col :span="12">
        <el-form-item label="Tên bảng" prop="tableName">
          <el-input v-model="formData.tableName" placeholder="Nhập tên bảng" />
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item label="Mô tả bảng" prop="tableComment">
          <el-input v-model="formData.tableComment" placeholder="Nhập giá trị" />
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item prop="className">
          <template #label>
            <span>
              Tên lớp thực thể
              <el-tooltip
                content="Tiền tố tên bảng được bỏ mặc định. Nếu trùng tên, thêm tiền tố để tránh trùng bí danh trong MyBatis."
                placement="top"
              >
                <Icon class="" icon="ep:question-filled" />
              </el-tooltip>
            </span>
          </template>
          <el-input v-model="formData.className" placeholder="Nhập giá trị" />
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item label="Tác giả" prop="author">
          <el-input v-model="formData.author" placeholder="Nhập giá trị" />
        </el-form-item>
      </el-col>
      <el-col :span="24">
        <el-form-item label="Ghi chú" prop="remark">
          <el-input v-model="formData.remark" :rows="3" type="textarea" />
        </el-form-item>
      </el-col>
    </el-row>
  </el-form>
</template>
<script lang="ts" setup>
import * as CodegenApi from '@/api/infra/codegen'
import { PropType } from 'vue'

defineOptions({ name: 'InfraCodegenBasicInfoForm' })

const props = defineProps({
  table: {
    type: Object as PropType<Nullable<CodegenApi.CodegenTableVO>>,
    default: () => null
  }
})

const formRef = ref()
const formData = ref({
  tableName: '',
  tableComment: '',
  className: '',
  author: '',
  remark: ''
})
const rules = reactive({
  tableName: [required],
  tableComment: [required],
  className: [required],
  author: [required]
})

/** 监听 table 属性，复制给 formData 属性 */
watch(
  () => props.table,
  (table) => {
    if (!table) return
    formData.value = table
  },
  {
    deep: true,
    immediate: true
  }
)

defineExpose({
  validate: async () => unref(formRef)?.validate()
})
</script>
