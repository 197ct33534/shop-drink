<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="120px"
      v-loading="formLoading"
    >
      <el-form-item label="Mã đơn" prop="orderId">
        <el-input disabled v-model="formData.orderId" placeholder="Nhập mã đơn" />
      </el-form-item>
      <el-form-item label="Tổng tiền đơn" prop="totalPrice">
        <el-input disabled v-model="formData.totalPrice" placeholder="Nhập tổng tiền đơn" />
      </el-form-item>
      <el-form-item label="Số tiền đã thanh toán" prop="payPrice">
        <el-input v-model="formData.payPrice" placeholder="Nhập số tiền đã thanh toán" />
      </el-form-item>
      <el-form-item label="Điểm tích lũy" prop="gainIntegral">
        <el-input v-model="formData.gainIntegral" placeholder="Nhập điểm tích lũy" />
      </el-form-item>
     
    </el-form>
    <template #footer>
      <el-button @click="submitForm" type="primary" :disabled="formLoading">Xác nhận</el-button>
      <el-button @click="dialogVisible = false">Hủy</el-button>
    </template>
  </Dialog>
</template>
<script setup lang="ts">
import * as StoreOrderApi from '@/api/mall/order/storeOrder'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  orderId: undefined,
  extendOrderId: undefined,
  uid: undefined,
  realName: undefined,
  userPhone: undefined,
  userAddress: undefined,
  cartId: undefined,
  freightPrice: undefined,
  totalNum: undefined,
  totalPrice: undefined,
  totalPostage: undefined,
  payPrice: undefined,
  payPostage: undefined,
  deductionPrice: undefined,
  couponId: undefined,
  couponPrice: undefined,
  paid: undefined,
  payTime: undefined,
  payType: undefined,
  status: undefined,
  refundStatus: undefined,
  refundReasonWapImg: undefined,
  refundReasonWapExplain: undefined,
  refundReasonTime: undefined,
  refundReasonWap: undefined,
  refundReason: undefined,
  refundPrice: undefined,
  deliverySn: undefined,
  deliveryName: undefined,
  deliveryType: undefined,
  deliveryId: undefined,
  gainIntegral: undefined,
  useIntegral: undefined,
  payIntegral: undefined,
  backIntegral: undefined,
  mark: undefined,
  unique: undefined,
  remark: undefined,
  merId: undefined,
  combinationId: undefined,
  pinkId: undefined,
  cost: undefined,
  seckillId: undefined,
  bargainId: undefined,
  verifyCode: undefined,
  storeId: undefined,
  shippingType: undefined,
  isChannel: undefined,
  isSystemDel: undefined
})
const formRules = reactive({
  totalPrice: [{ required: true, message: 'Nhập tổng tiền đơn', trigger: 'blur' }],
  payPrice: [{ required: true, message: 'Nhập số tiền đã thanh toán', trigger: 'blur' }],
  gainIntegral: [{ required: true, message: 'Nhập điểm tích lũy', trigger: 'blur' }]
})
const formRef = ref() // 表单 Ref

/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  dialogVisible.value = true
  dialogTitle.value = t('action.' + type)
  formType.value = type
  resetForm()
  // 提交请求
  if (id) {
    formLoading.value = true
    try {
      formData.value = await StoreOrderApi.getStoreOrder(id)
    } finally {
      formLoading.value = false
    }
  }
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

/** 提交表单 */
const emit = defineEmits(['success']) // 定义 success 事件，用于操作成功后的回调
const submitForm = async () => {
  // 提交请求
  if (!formRef) return
  const valid = await formRef.value.validate()
  if (!valid) return
  // 提交请求
  formLoading.value = true
  try {
    const data = formData.value as unknown as StoreOrderApi.StoreOrderVO
    await StoreOrderApi.updateStoreOrder(data)
    message.success(t('common.updateSuccess'))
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
    orderId: undefined,
    extendOrderId: undefined,
    uid: undefined,
    realName: undefined,
    userPhone: undefined,
    userAddress: undefined,
    cartId: undefined,
    freightPrice: undefined,
    totalNum: undefined,
    totalPrice: undefined,
    totalPostage: undefined,
    payPrice: undefined,
    payPostage: undefined,
    deductionPrice: undefined,
    couponId: undefined,
    couponPrice: undefined,
    paid: undefined,
    payTime: undefined,
    payType: undefined,
    status: undefined,
    refundStatus: undefined,
    refundReasonWapImg: undefined,
    refundReasonWapExplain: undefined,
    refundReasonTime: undefined,
    refundReasonWap: undefined,
    refundReason: undefined,
    refundPrice: undefined,
    deliverySn: undefined,
    deliveryName: undefined,
    deliveryType: undefined,
    deliveryId: undefined,
    gainIntegral: undefined,
    useIntegral: undefined,
    payIntegral: undefined,
    backIntegral: undefined,
    mark: undefined,
    unique: undefined,
    remark: undefined,
    merId: undefined,
    combinationId: undefined,
    pinkId: undefined,
    cost: undefined,
    seckillId: undefined,
    bargainId: undefined,
    verifyCode: undefined,
    storeId: undefined,
    shippingType: undefined,
    isChannel: undefined,
    isSystemDel: undefined
  }
  formRef.value?.resetFields()
}
</script>
