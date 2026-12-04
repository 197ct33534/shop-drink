<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="150px"
      v-loading="formLoading"
    >
      <el-form-item label="Kênh thanh toán" prop="payType">
        <el-select v-model="formData.payType">
          <el-option label="Alipay" value="aliPay" />
          <el-option label="WeChat Pay" value="wxPay" />
        </el-select>
      </el-form-item>
      <el-form-item label="Mã cấu hình" prop="detailsId">
        <el-select v-model="formData.detailsId">
          <!-- <el-option  :value="tenantId" /> -->
          <el-option label="WeChat Pay Mini Program" :value="'wx_miniapp'" />
          <el-option label="WeChat Pay Official Account" :value="'wx_wechat'" />
          <el-option label="WeChat Pay H5" :value="'wx_h5'" />
          <el-option label="Alipay H5" :value="'ali_h5'" />
        </el-select>
      </el-form-item>
      <!-- <el-form-item label="支付id" prop="detailsId">
        <el-input v-model="formData.detailsId" placeholder="Nhập Mã cấu hình" />
      </el-form-item> -->
      <el-form-item label="ID ứng dụng" prop="appid">
        <el-input v-model="formData.appid" placeholder="Nhập ID ứng dụng" />
      </el-form-item>
      <el-form-item label="ID đơn vị WeChat Pay" prop="mchId">
        <el-input v-model="formData.mchId" placeholder="Nhập ID đơn vị WeChat Pay" />
      </el-form-item>
      <el-form-item label="ID đơn vị Alipay" prop="seller">
        <el-input v-model="formData.seller" placeholder="Nhập ID đơn vị Alipay" />
      </el-form-item>
      <el-form-item label="Cách lưu chứng chỉ" prop="certStoreType">
        <el-select v-model="formData.certStoreType" placeholder="Chọn cách lưu chứng chỉ" clearable>
          <el-option label="PATH" value="PATH" />
          <el-option label="STR" value="STR" />
          <el-option label="INPUT_STREAM" value="INPUT_STREAM" />
          <el-option label="CLASS_PATH" value="CLASS_PATH" />
          <el-option label="URL" value="URL" />
        </el-select>
        <div style="color: red;">Chọn cách lưu nếu kênh yêu cầu chứng chỉ.</div>
      </el-form-item>
      <el-form-item label="Khóa riêng hoặc chứng chỉ khóa riêng" prop="keyPrivate">
        <el-input v-model="formData.keyPrivate" placeholder="Nhập Khóa riêng hoặc chứng chỉ khóa riêng" />
      </el-form-item>
      <el-form-item label="Khóa công khai hoặc chứng chỉ khóa công khai" prop="keyPublic">
        <el-input v-model="formData.keyPublic" placeholder="Nhập Khóa công khai hoặc chứng chỉ khóa công khai" />
      </el-form-item>
      <el-form-item label="Chứng chỉ bổ sung" prop="keyCert">
        <el-input v-model="formData.keyCert" placeholder="Nhập chứng chỉ bổ sung nếu kênh yêu cầu" />
      </el-form-item>
      <el-form-item label="Mật khẩu chứng chỉ" prop="keyCertPwd">
        <el-input v-model="formData.keyCertPwd" placeholder="Nhập mật khẩu chứng chỉ" />
      </el-form-item>
      <el-form-item label="URL webhook" prop="notifyUrl">
        <el-input v-model="formData.notifyUrl" placeholder="Nhập URL webhook" />
      </el-form-item>
      <el-form-item label="URL chuyển hướng" prop="returnUrl">
        <el-input v-model="formData.returnUrl" placeholder="Nhập URL chuyển hướng sau khi thanh toán" />
      </el-form-item>
      <el-form-item label="Thuật toán ký" prop="signType">
        <el-select v-model="formData.signType" placeholder="Chọn thuật toán ký">
          <el-option label="RSA" value="RSA" />
          <el-option label="RSA2" value="RSA2" />
          <el-option label="MD5" value="MD5" />
        </el-select>
      </el-form-item>
      <el-form-item label="ID ứng dụng con" prop="subAppId">
        <el-input v-model="formData.subAppId" placeholder="Nhập ID ứng dụng con" />
      </el-form-item>
      <el-form-item label="ID đơn vị thanh toán phụ" prop="subMchId">
        <el-input v-model="formData.subMchId" placeholder="Nhập ID đơn vị thanh toán phụ" />
      </el-form-item>
      <el-form-item label="Môi trường thử nghiệm" prop="isTest">
        <el-radio-group v-model="formData.isTest">
          <el-radio :label="1">Có</el-radio>
          <el-radio :label="0">Không</el-radio>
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
import * as MerchantDetailsApi from '@/api/pay/merchantDetails'
import { getTenantId } from '@/utils/auth'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const tenantId = ref(getTenantId())

console.log('tenantId:',tenantId.value)

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  detailsId: undefined,
  payType: undefined,
  appid: undefined,
  mchId: undefined,
  certStoreType: undefined,
  keyPrivate: undefined,
  keyPublic: undefined,
  keyCert: undefined,
  keyCertPwd: undefined,
  notifyUrl: undefined,
  returnUrl: undefined,
  signType: undefined,
  seller: undefined,
  subAppId: undefined,
  subMchId: undefined,
  inputCharset: undefined,
  isTest: undefined
})
const formRules = reactive({
  payType: [{ required: true, message: 'Chọn hoặc nhập Kênh thanh toán', trigger: 'change' }],
  detailsId: [{ required: true, message: 'Chọn hoặc nhập Mã cấu hình', trigger: 'change' }],
  appid: [{ required: true, message: 'Chọn hoặc nhập ID ứng dụng', trigger: 'change' }],
  signType: [{ required: true, message: 'Chọn hoặc nhập Thuật toán ký', trigger: 'change' }],
  notifyUrl: [{ required: true, message: 'Chọn hoặc nhập URL webhook', trigger: 'blur' }]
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
      formData.value = await MerchantDetailsApi.getMerchantDetails(id)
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
    const data = formData.value as unknown as MerchantDetailsApi.MerchantDetailsVO
    if (formType.value === 'create') {
      await MerchantDetailsApi.createMerchantDetails(data)
      message.success(t('common.createSuccess'))
    } else {
      await MerchantDetailsApi.updateMerchantDetails(data)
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
    detailsId: undefined,
    payType: undefined,
    appid: undefined,
    mchId: undefined,
    certStoreType: undefined,
    keyPrivate: undefined,
    keyPublic: undefined,
    keyCert: undefined,
    keyCertPwd: undefined,
    notifyUrl: undefined,
    returnUrl: undefined,
    signType: undefined,
    seller: undefined,
    subAppId: undefined,
    subMchId: undefined,
    inputCharset: undefined,
    isTest: 1
  }
  formRef.value?.resetFields()
}
</script>
