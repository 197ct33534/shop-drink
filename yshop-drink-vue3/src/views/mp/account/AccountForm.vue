<template>
  <Dialog v-model="dialogVisible" :title="dialogTitle">
    <el-form
      ref="formRef"
      v-loading="formLoading"
      :model="formData"
      :rules="rules"
      label-width="120px"
    >
      <el-form-item label="Tên" prop="name">
        <el-input v-model="formData.name" placeholder="Nhập tên" />
      </el-form-item>
      <el-form-item label="ID WeChat" prop="account">
        <template #label>
          <span>
            <el-tooltip
              content="Xem ID WeChat trong phần chi tiết tài khoản trên mp.weixin.qq.com."
              placement="top"
            >
              <Icon icon="ep:question-filled" style="vertical-align: middle" />
            </el-tooltip>
            ID WeChat
          </span>
        </template>
        <el-input v-model="formData.account" placeholder="Nhập ID WeChat" />
      </el-form-item>
      <el-form-item label="appId" prop="appId">
        <template #label>
          <span>
            <el-tooltip
              content="Xem AppID của nhà phát triển trong phần cài đặt cơ bản trên mp.weixin.qq.com."
              placement="top"
            >
              <Icon icon="ep:question-filled" style="vertical-align: middle" />
            </el-tooltip>
            appId
          </span>
        </template>
        <el-input v-model="formData.appId" placeholder="Nhập tài khoản WeChat appId" />
      </el-form-item>
      <el-form-item label="appSecret" prop="appSecret">
        <template #label>
          <span>
            <el-tooltip
              content="Xem AppSecret của nhà phát triển trong phần cài đặt cơ bản trên mp.weixin.qq.com."
              placement="top"
            >
              <Icon icon="ep:question-filled" style="vertical-align: middle" />
            </el-tooltip>
            appSecret
          </span>
        </template>
        <el-input v-model="formData.appSecret" placeholder="Nhập tài khoản WeChat appSecret" />
      </el-form-item>
      <el-form-item label="token" prop="token">
        <el-input v-model="formData.token" placeholder="Nhập token của tài khoản WeChat" />
      </el-form-item>
      <el-form-item label="Khóa mã hóa tin nhắn" prop="aesKey">
        <el-input v-model="formData.aesKey" placeholder="Nhập khóa mã hóa tin nhắn" />
      </el-form-item>
      <el-form-item label="Ghi chú" prop="remark">
        <el-input v-model="formData.remark" placeholder="Nhập ghi chú" type="textarea" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="formLoading" type="primary" @click="submitForm">Lưu</el-button>
      <el-button @click="dialogVisible = false">Hủy</el-button>
    </template>
  </Dialog>
</template>
<script lang="ts" setup>
import * as AccountApi from '@/api/mp/account'

defineOptions({ name: 'MpAccountForm' })

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  name: '',
  account: '',
  appId: '',
  appSecret: '',
  token: '',
  aesKey: '',
  remark: ''
})
const rules = reactive({
  name: [{ required: true, message: 'Nhập tên', trigger: 'blur' }],
  account: [{ required: true, message: 'Nhập tài khoản WeChat', trigger: 'blur' }],
  appId: [{ required: true, message: 'Nhập AppID của tài khoản WeChat', trigger: 'blur' }],
  appSecret: [{ required: true, message: 'Nhập AppSecret của tài khoản WeChat', trigger: 'blur' }],
  token: [{ required: true, message: 'Nhập token của tài khoản WeChat', trigger: 'blur' }]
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
      formData.value = await AccountApi.getAccount(id)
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
    const data = formData.value
    if (formType.value === 'create') {
      await AccountApi.createAccount(data)
      message.success(t('common.createSuccess'))
    } else {
      await AccountApi.updateAccount(data)
      message.success(t('common.updateSuccess'))
    }
    dialogVisible.value = false
    // 发送操作成功的事件
    emit('success')
  } finally {
    formLoading.value = false
  }
}

/** 表单重置 */
const resetForm = () => {
  formData.value = {
    id: undefined,
    name: '',
    account: '',
    appId: '',
    appSecret: '',
    token: '',
    aesKey: '',
    remark: ''
  }
  formRef.value?.resetFields()
}
</script>
