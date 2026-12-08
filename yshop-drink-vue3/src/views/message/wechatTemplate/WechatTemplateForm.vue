<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="100px"
      v-loading="formLoading"
    >
     <el-form-item label="Loại tin nhắn" prop="type">
        <el-select v-model="formData.type" placeholder="Chọn loại tin nhắn">
          <el-option label="Chọn loại tin nhắn" value="" />
          <el-option label="Tin nhắn theo mẫu" value="template" />
          <el-option label="Tin nhắn đăng ký" value="subscribe" />
        </el-select>
      </el-form-item>
      <el-form-item label="Mã mẫu" prop="tempkey">
        <el-input v-model="formData.tempkey" placeholder="Nhập mã mẫu" />
      </el-form-item>
      <el-form-item label="Tên mẫu" prop="name">
        <el-input v-model="formData.name" placeholder="Nhập tên mẫu" />
      </el-form-item>
      <el-form-item label="ID mẫu WeChat" prop="tempid">
        <el-input v-model="formData.tempid" placeholder="Nhập ID mẫu WeChat" />
      </el-form-item>
    
      <el-form-item label="Trạng thái" prop="status">
        <el-radio-group v-model="formData.status">
          <el-radio :label="1">Bật</el-radio>
          <el-radio :label="0">Tắt</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="submitForm" type="primary" :disabled="formLoading">Lưu</el-button>
      <el-button @click="dialogVisible = false">Hủy</el-button>
    </template>
  </Dialog>
</template>
<script setup lang="ts">
import * as WechatTemplateApi from '@/api/message/wechatTemplate'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  tempkey: undefined,
  name: undefined,
  content: undefined,
  tempid: undefined,
  status: undefined,
  type: undefined
})
const formRules = reactive({
  tempkey: [{ required: true, message: 'Nhập mã mẫu', trigger: 'blur' }],
  name: [{ required: true, message: 'Nhập tên mẫu', trigger: 'blur' }],
  tempid: [{ required: true, message: 'Nhập ID mẫu WeChat', trigger: 'blur' }],
  type: [{ required: true, message: 'Chọn loại tin nhắn', trigger: 'blur' }]
})
const formRef = ref() // 表单 Ref

/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  dialogVisible.value = true
  dialogTitle.value = t('action.' + type)
  formType.value = type
  resetForm()
  // 修改时，设置数据
  if (id) {
    formLoading.value = true
    try {
      formData.value = await WechatTemplateApi.getWechatTemplate(id)
    } finally {
      formLoading.value = false
    }
  }
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

/** 提交表单 */
const emit = defineEmits(['success']) // 定义 success 事件，用于操作成功后的回调
const submitForm = async () => {
  // 校验表单
  if (!formRef) return
  const valid = await formRef.value.validate()
  if (!valid) return
  // 提交请求
  formLoading.value = true
  try {
    const data = formData.value as unknown as WechatTemplateApi.WechatTemplateVO
    if (formType.value === 'create') {
      await WechatTemplateApi.createWechatTemplate(data)
      message.success(t('common.createSuccess'))
    } else {
      await WechatTemplateApi.updateWechatTemplate(data)
      message.success(t('common.updateSuccess'))
    }
    dialogVisible.value = false
    // 发送操作成功的事件
    emit('success')
  } finally {
    formLoading.value = false
  }
}

/** 重置表单 */
const resetForm = () => {
  formData.value = {
    id: undefined,
    tempkey: undefined,
    name: undefined,
    content: undefined,
    tempid: undefined,
    status: 1,
    type: undefined
  }
  formRef.value?.resetFields()
}
</script>
