<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="auto"
      v-loading="formLoading"
    >
      <el-form-item label="Tài khoản" prop="username">
        <el-input v-model="formData.username" placeholder="Nhập tài khoản" />
      </el-form-item>
      <el-form-item label="Biệt danh" prop="nickname">
        <el-input v-model="formData.nickname" placeholder="Nhập biệt danh" />
      </el-form-item>
      <el-form-item label="Số điện thoại" prop="mobile">
        <el-input v-model="formData.mobile" placeholder="Nhập số điện thoại" />
      </el-form-item>
      <el-form-item label="Họ tên" prop="realName">
        <el-input v-model="formData.realName" placeholder="Nhập họ tên" />
      </el-form-item>
      <el-form-item label="Ngày sinh" prop="birthday">
        <el-input v-model="formData.birthday" placeholder="Nhập ngày sinh" />
      </el-form-item>
      <el-form-item label="Ghi chú" prop="mark">
        <el-input v-model="formData.mark" placeholder="Nhập ghi chú" />
      </el-form-item>
      <el-form-item label="Số dư" prop="nowMoney">
        <el-input v-model="formData.nowMoney" placeholder="Nhập số dư" />
      </el-form-item>
      <el-form-item label="Hoa hồng" prop="brokeragePrice">
        <el-input v-model="formData.brokeragePrice" placeholder="Nhập hoa hồng" />
      </el-form-item>
      <el-form-item label="Điểm tích lũy" prop="integral">
        <el-input v-model="formData.integral" placeholder="Nhập điểm còn lại" />
      </el-form-item>
      <!-- <el-form-item label="等级" prop="level">
        <el-input v-model="formData.level" placeholder="Nhập hạng" />
      </el-form-item> -->
      <!-- <el-form-item label="是否为推广员" prop="isPromoter">
        <el-input v-model="formData.isPromoter" placeholder="Nhập trạng thái giới thiệu" />
      </el-form-item> -->
      <el-form-item label="Địa chỉ chi tiết" prop="addres">
        <el-input v-model="formData.addres" placeholder="Nhập địa chỉ chi tiết" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="submitForm" type="primary" :disabled="formLoading">Lưu</el-button>
      <el-button @click="dialogVisible = false">Hủy</el-button>
    </template>
  </Dialog>
</template>
<script setup lang="ts">
import * as UserApi from '@/api/member/user'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  username: undefined,
  password: undefined,
  realName: undefined,
  birthday: undefined,
  cardId: undefined,
  mark: undefined,
  partnerId: undefined,
  groupId: undefined,
  nickname: undefined,
  avatar: undefined,
  mobile: undefined,
  addIp: undefined,
  lastIp: undefined,
  nowMoney: undefined,
  brokeragePrice: undefined,
  integral: undefined,
  signNum: undefined,
  status: undefined,
  level: undefined,
  spreadUid: undefined,
  spreadTime: undefined,
  userType: undefined,
  isPromoter: undefined,
  payCount: undefined,
  spreadCount: undefined,
  addres: undefined,
  adminid: undefined,
  loginType: undefined,
  wxProfile: undefined
})
const formRules = reactive({
  username: [{ required: true, message: 'Nhập tài khoản', trigger: 'blur' }],
  nickname: [{ required: true, message: 'Nhập biệt danh', trigger: 'blur' }],
  mobile: [{ required: true, message: 'Nhập số điện thoại', trigger: 'blur' }]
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
      formData.value = await UserApi.getUser(id)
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
    const data = formData.value as unknown as UserApi.UserVO
    if (formType.value === 'create') {
      await UserApi.createUser(data)
      message.success(t('common.createSuccess'))
    } else {
      await UserApi.updateUser(data)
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
    username: undefined,
    password: undefined,
    realName: undefined,
    birthday: undefined,
    cardId: undefined,
    mark: undefined,
    partnerId: undefined,
    groupId: undefined,
    nickname: undefined,
    avatar: undefined,
    mobile: undefined,
    addIp: undefined,
    lastIp: undefined,
    nowMoney: undefined,
    brokeragePrice: undefined,
    integral: undefined,
    signNum: undefined,
    status: undefined,
    level: undefined,
    spreadUid: undefined,
    spreadTime: undefined,
    userType: undefined,
    isPromoter: undefined,
    payCount: undefined,
    spreadCount: undefined,
    addres: undefined,
    adminid: undefined,
    loginType: undefined,
    wxProfile: undefined
  }
  formRef.value?.resetFields()
}
</script>
