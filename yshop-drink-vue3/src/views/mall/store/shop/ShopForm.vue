<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible" width="50%">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="150px"
      v-loading="formLoading"
    >
      <el-form-item label="Tên chi nhánh" prop="name">
        <el-input v-model="formData.name" placeholder="Nhập Tên chi nhánh" />
      </el-form-item>
      <el-form-item label="Số điện thoại" prop="mobile">
        <el-input v-model="formData.mobile" placeholder="Nhập Số điện thoại" />
      </el-form-item>
      <el-form-item label="Ảnh đại diện" prop="image">
          <Materials v-model="formData.image" num="1" type="image" />
      </el-form-item>
      <el-form-item label="Ảnh chi nhánh" prop="images">
        <Materials v-model="formData.images" num="5" type="image" />
      </el-form-item>
      <el-form-item label="Giờ mở cửa" prop="startTime">
        <el-time-picker v-model="formData.startTime" placeholder="Chọn Giờ mở cửa" />
      </el-form-item>
      <el-form-item label="Giờ đóng cửa" prop="endTime">
        <el-time-picker v-model="formData.endTime" placeholder="Chọn Giờ đóng cửa" />
      </el-form-item>
      <el-form-item v-if="mapEnabled" label="Chọn vị trí trên bản đồ" prop="addressMap">
        <el-button @click="openForm"  type="primary">Chọn vị trí</el-button>
      </el-form-item>
      <el-form-item label="Địa chỉ định vị" prop="addressMap">
        <el-input v-model="formData.addressMap" placeholder="Nhập địa chỉ định vị" />
      </el-form-item>
      <el-form-item label="Kinh độ" prop="lng">
        <el-input v-model="formData.lng" placeholder="Nhập kinh độ" />
      </el-form-item>
      <el-form-item label="Vĩ độ" prop="lat">
        <el-input v-model="formData.lat" placeholder="Nhập vĩ độ" />
      </el-form-item>
      <el-form-item label="Địa chỉ" prop="address">
        <el-input v-model="formData.address" placeholder="Nhập Địa chỉ" />
      </el-form-item>
      <el-form-item label="Bán kính giao hàng (km)" prop="distance">
        <el-input v-model="formData.distance" placeholder="Nhập bán kính giao hàng (km), 0 nếu không giao" />
      </el-form-item>
      <el-form-item label="Đơn tối thiểu" prop="minPrice">
        <el-input v-model="formData.minPrice" placeholder="Nhập Đơn tối thiểu" />
      </el-form-item>
      <el-form-item label="Phí giao hàng" prop="deliveryPrice">
        <el-input v-model="formData.deliveryPrice" placeholder="Nhập Phí giao hàng" />
      </el-form-item>
      <el-form-item label="Thông báo" prop="notice">
        <el-input type="textarea" rows="5"  v-model="formData.notice" placeholder="Nhập Thông báo" />
      </el-form-item>
      <el-form-item label="Nhân viên của chi nhánh" prop="adminId" v-if ='isShow'>
        <el-select
          v-model="formData.adminId"
          multiple
          placeholder="Chọn tài khoản"
        >
          <el-option
            v-for="item in adminUsers"
            :key="item.id"
            :label="item.nickname"
            :value="item.id"
          />
        </el-select>
        <div style="color: red;">Tài khoản được chọn sẽ quản lý chi nhánh này</div>
      </el-form-item>
      <el-form-item label="Hoạt động" prop="status">
        <el-radio-group v-model="formData.status">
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
  <MyMap v-if="mapEnabled" ref="formRef1" @mapConfirm="mapConfirm" />
</template>
<script setup lang="ts">
import * as ShopApi from '@/api/mall/store/shop'
import * as UserApi from '@/api/system/user'
import MyMap from './map.vue'

const mapEnabled = Boolean(import.meta.env.VITE_BAIDU_MAP_AK?.trim())
import { CACHE_KEY, useCache } from '@/hooks/web/useCache'

const { wsCache } = useCache()

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - Thêm mới；update - 修改
const formData = ref({
  id: undefined,
  name: undefined,
  mobile: undefined,
  image: undefined,
  images: undefined,
  address: undefined,
  addressMap: undefined,
  lng: undefined,
  lat: undefined,
  distance: undefined,
  minPrice: undefined,
  deliveryPrice: undefined,
  notice: undefined,
  status: undefined,
  adminId: undefined,
  uniprintId: undefined,
  startTime: undefined,
  endTime: undefined
})
const formRules = reactive({
  name: [{ required: true, message: 'Tên chi nhánh là bắt buộc', trigger: 'blur' }],
  mobile: [{ required: true, message: 'Số điện thoại là bắt buộc', trigger: 'blur' }],
  image: [{ required: true, message: 'Thêm ảnh đại diện', trigger: 'blur' }],
  images: [{ required: true, message: 'Thêm ảnh chi nhánh', trigger: 'blur' }],
  address: [{ required: true, message: 'Địa chỉ là bắt buộc', trigger: 'blur' }],
  addressMap: [{ required: true, message: 'Nhập địa chỉ định vị', trigger: 'blur' }],
  lng: [{ required: true, message: 'Nhập kinh độ', trigger: 'blur' }],
  lat: [{ required: true, message: 'Nhập vĩ độ', trigger: 'blur' }],
  distance: [{ required: true, message: 'Nhập bán kính giao hàng. Nhập 0 nếu không giao hàng', trigger: 'blur' }],
  minPrice: [{ required: true, message: 'Đơn tối thiểu là bắt buộc', trigger: 'blur' }],
  deliveryPrice: [{ required: true, message: 'Phí giao hàng là bắt buộc', trigger: 'blur' }],
  notice: [{ required: true, message: 'Thông báo là bắt buộc', trigger: 'blur' }],
  status: [{ required: true, message: 'Chọn trạng thái hoạt động', trigger: 'blur' }],
  adminId: [{ required: true, message: 'Chọn nhân viên của chi nhánh', trigger: 'blur' }],
  startTime: [{ required: true, message: 'Giờ mở cửa là bắt buộc', trigger: 'blur' }],
  endTime: [{ required: true, message: 'Giờ đóng cửa là bắt buộc', trigger: 'blur' }]
})
const formRef = ref() // 表单 Ref

const adminUsers = ref([])
const isShow = ref(true)

/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  const user = wsCache.get(CACHE_KEY.USER)

  if(user.user.shopId > 0) {
    isShow.value = false
  }
  dialogVisible.value = true
  dialogTitle.value = t('action.' + type)
  formType.value = type
  resetForm()
  getList()
  // 修改时，设置数据
  if (id) {
    formLoading.value = true
    try {
      formData.value = await ShopApi.getShop(id)
      formData.value.adminId = formData.value.adminId.map(Number)
    } finally {
      formLoading.value = false
    }
  }
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

/** 提交表单 */
const emit = defineEmits(['success']) // 定义 success 事件，用于Đã cập nhật trạng thái bán后的回调
const submitForm = async () => {
  // 校验表单
  if (!formRef) return
  const valid = await formRef.value.validate()
  if (!valid) return
  // 提交请求
  formLoading.value = true
  try {
    const data = formData.value as unknown as ShopApi.ShopVO
    if (formType.value === 'create') {
      await ShopApi.createShop(data)
      message.success(t('common.createSuccess'))
    } else {
      await ShopApi.updateShop(data)
      message.success(t('common.updateSuccess'))
    }
    dialogVisible.value = false
    // 发送操作成功的事件
    emit('success')
  } finally {
    formLoading.value = false
  }
}

const formRef1 = ref() // 表单 Ref
const openForm = () => {
  formRef1.value.open()
}

const mapConfirm = (mapResult) => {
  console.log('mapResult:',mapResult)
  formData.value.addressMap = mapResult.address
  formData.value.lng = mapResult.point.lng
  formData.value.lat = mapResult.point.lat
}

const getList = async () => {
  try {
    const data = await UserApi.getSimpleUserList()
    let arr = data.filter(elem => elem.id !== 1);
    adminUsers.value = arr

  } finally {
    
  }
}




/** 重置表单 */
const resetForm = () => {
  formData.value = {
    id: undefined,
    name: undefined,
    mobile: undefined,
    image: undefined,
    images: undefined,
    address: undefined,
    addressMap: undefined,
    lng: undefined,
    lat: undefined,
    distance: undefined,
    minPrice: undefined,
    deliveryPrice: undefined,
    notice: undefined,
    status: 1,
    adminId: undefined,
    uniprintId: undefined,
    startTime: undefined,
    endTime: undefined
  }
  formRef.value?.resetFields()
}
</script>
<style scoped>
.map {
  width: 100%;
  height: 300px;
}
</style>
