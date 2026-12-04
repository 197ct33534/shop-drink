<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="100px"
      v-loading="formLoading"
    >
      <el-form-item label="Loại dịch vụ" prop="type">
        <el-select v-model="formData.type" placeholder="Chọn loại dịch vụ">
          <el-option label="Chọn loại dịch vụ" value="" />
          <el-option label="Trang" value="pages" />
          <el-option label="Mở Mini App" value="miniprogram" />
          <el-option label="Nội dung" value="content" />
          <el-option label="Điện thoại" value="call" />
        </el-select>
      </el-form-item>
      <el-form-item label="Tiêu đề" prop="name">
        <el-input v-model="formData.name" placeholder="Nhập tiêu đề" />
      </el-form-item>
      <el-form-item label="Biểu tượng" prop="image">
          <Materials v-model="formData.image" num="1" type="image" />
      </el-form-item>
      <el-form-item label="ID Mini App" prop="appId">
        <el-input v-model="formData.appId" placeholder="Nhập ID Mini App" />
      </el-form-item>
      <el-form-item label="Đường dẫn trang" prop="pages">
        <el-input v-model="formData.pages" placeholder="Nhập đường dẫn trang" />
      </el-form-item>
      <el-form-item label="Nội dung">
        <Editor v-model="formData.content" height="150px" />
      </el-form-item>
      <el-form-item label="Điện thoại" prop="phone">
        <el-input v-model="formData.phone" placeholder="Nhập số điện thoại" />
      </el-form-item>
      <el-form-item label="Thứ tự hiển thị" prop="weigh">
        <el-input v-model="formData.weigh" placeholder="Nhập thứ tự hiển thị" />
      </el-form-item>
      <el-form-item label="Trạng thái" prop="status">
        <el-radio-group v-model="formData.status">
          <el-radio :label="1">Hiển thị</el-radio>
          <el-radio :label="0">Ẩn</el-radio>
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
import * as ServiceApi from '@/api/mall/shop/service'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  name: undefined,
  image: undefined,
  type: undefined,
  content: '',
  pid: undefined,
  appId: undefined,
  pages: undefined,
  phone: undefined,
  weigh: undefined,
  status: 1
})
const formRules = reactive({
  type: [{ required: true, message: 'Chọn loại dịch vụ', trigger: 'blur' }],
  name: [{ required: true, message: 'Nhập tiêu đề', trigger: 'blur' }],
  image: [{ required: true, message: 'Chọn biểu tượng', trigger: 'blur' }]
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
      formData.value = await ServiceApi.getService(id)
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
    const data = formData.value as unknown as ServiceApi.ServiceVO
    if (formType.value === 'create') {
      await ServiceApi.createService(data)
      message.success(t('common.createSuccess'))
    } else {
      await ServiceApi.updateService(data)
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
    name: undefined,
    image: undefined,
    type: undefined,
    content: '',
    pid: undefined,
    appId: undefined,
    pages: undefined,
    phone: undefined,
    weigh: undefined,
    status: 1
  }
  formRef.value?.resetFields()
}
</script>
