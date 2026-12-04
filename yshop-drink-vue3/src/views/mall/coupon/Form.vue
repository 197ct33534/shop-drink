<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="120px"
      v-loading="formLoading"
    >
      <el-form-item label="Chi nhánh áp dụng" prop="shopId">
        <el-select
          v-model="formData.shopId"
          placeholder="Chọn chi nhánh"
        >
          <el-option
            v-for="item in shopList"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="Hình thức áp dụng" prop="type">
        <el-radio-group v-model="formData.type">
          <el-radio :label="0">Mọi hình thức</el-radio>
          <el-radio :label="1">Tự đến lấy</el-radio>
          <el-radio :label="2">Giao hàng</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="Mã đổi" prop="exchangeCode">
        <el-input v-model="formData.exchangeCode" placeholder="Nhập mã đổi" />
      </el-form-item>
      <el-form-item label="Hình ảnh" prop="image">
          <Materials v-model="formData.image" num="1" type="image" />
      </el-form-item>
      <el-form-item label="Tên mã giảm giá" prop="title">
        <el-input v-model="formData.title" placeholder="Nhập tên mã giảm giá" />
      </el-form-item>
      <el-form-item label="Giá trị đơn tối thiểu" prop="least">
        <el-input v-model="formData.least" placeholder="Nhập giá trị đơn tối thiểu" />
      </el-form-item>
      <el-form-item label="Mức giảm" prop="value">
        <el-input v-model="formData.value" placeholder="Nhập mức giảm" />
      </el-form-item>
      <el-form-item label="Bắt đầu" prop="startTime">
        <el-date-picker
          v-model="formData.startTime"
          type="date"
          value-format="x"
          placeholder="Chọn thời gian bắt đầu"
        />
      </el-form-item>
      <el-form-item label="Kết thúc" prop="endTime">
        <el-date-picker
          v-model="formData.endTime"
          type="date"
          value-format="x"
          placeholder="Chọn thời gian kết thúc"
        />
      </el-form-item>
      <el-form-item label="Số lượng phát hành" prop="distribute">
        <el-input v-model="formData.distribute" placeholder="Nhập số lượng phát hành" />
      </el-form-item>
      <el-form-item label="Điểm cần đổi" prop="score">
        <el-input v-model="formData.score" placeholder="Nhập số điểm cần đổi" />
      </el-form-item>
      <el-form-item label="Giới hạn mỗi khách" prop="limit">
        <el-input v-model="formData.limit" placeholder="Nhập giới hạn mỗi khách" />
      </el-form-item>
      <el-form-item label="Hướng dẫn sử dụng" prop="instructions">
        <el-input type="textarea" rows="5"  v-model="formData.instructions" placeholder="Nhập hướng dẫn sử dụng" />
      </el-form-item>
      <el-form-item label="Trạng thái hiển thị" prop="isSwitch">
        <el-radio-group v-model="formData.isSwitch">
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
import * as Api from '@/api/mall/coupon/'
import * as ShopApi from '@/api/mall/store/shop'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  shopId: undefined,
  shopName: undefined,
  title: undefined,
  isSwitch: undefined,
  least: undefined,
  value: undefined,
  startTime: undefined,
  endTime: undefined,
  weigh: undefined,
  type: undefined,
  exchangeCode: undefined,
  receive: undefined,
  distribute: undefined,
  score: undefined,
  instructions: undefined,
  image: undefined,
  limit: undefined
})
const shopList = ref([])
const formRules = reactive({
  shopId: [{ required: true, message: 'Chọn chi nhánh áp dụng mã', trigger: 'blur' }],
  title: [{ required: true, message: 'Nhập tên mã giảm giá', trigger: 'blur' }],
  least: [{ required: true, message: 'Nhập giá trị đơn tối thiểu', trigger: 'blur' }],
  value: [{ required: true, message: 'Nhập mức giảm', trigger: 'blur' }],
  startTime: [{ required: true, message: 'Chọn thời gian bắt đầu', trigger: 'blur' }],
  endTime: [{ required: true, message: 'Chọn thời gian kết thúc', trigger: 'blur' }],
  type: [{ required: true, message: 'Chọn hình thức áp dụng', trigger: 'blur' }],
  distribute: [{ required: true, message: 'Nhập số lượng phát hành', trigger: 'blur' }],
  limit: [{ required: true, message: 'Nhập giới hạn mỗi khách', trigger: 'blur' }],
  instructions: [{ required: true, message: 'Nhập hướng dẫn sử dụng', trigger: 'blur' }]
})
const formRef = ref() // 表单 Ref

/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  dialogVisible.value = true
  dialogTitle.value = t('action.' + type)
  formType.value = type
  resetForm()
  getList()
  // 修改时，设置数据
  if (id) {
    formLoading.value = true
    try {
      formData.value = await Api.getCoupon(id)
      formData.value.shopId = Number(formData.value.shopId)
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
    const data = formData.value as unknown as Api.VO
    if (formType.value === 'create') {
      await Api.createCoupon(data)
      message.success(t('common.createSuccess'))
    } else {
      await Api.updateCoupon(data)
      message.success(t('common.updateSuccess'))
    }
    dialogVisible.value = false
    // 发送操作成功的事件
    emit('success')
  } finally {
    formLoading.value = false
  }
}
const getList = async () => {
  try {
    const data = await ShopApi.getShopList()
    shopList.value = data

  } finally {
    
  }
}
/** 重置表单 */
const resetForm = () => {
  formData.value = {
    id: undefined,
    shopId: undefined,
    shopName: undefined,
    title: undefined,
    isSwitch: 1,
    least: undefined,
    value: undefined,
    startTime: undefined,
    endTime: undefined,
    weigh: undefined,
    type: 0,
    exchangeCode: undefined,
    receive: undefined,
    distribute: undefined,
    score: undefined,
    instructions: undefined,
    image: undefined,
    limit: undefined
  }
  formRef.value?.resetFields()
}
</script>
