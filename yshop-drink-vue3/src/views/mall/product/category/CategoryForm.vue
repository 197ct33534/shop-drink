<template>
  <Dialog :title="dialogTitle" v-model="dialogVisible">
    <el-form
      ref="formRef"
      :model="formData"
      :rules="formRules"
      label-width="auto"
      v-loading="formLoading"
    >
      <el-form-item label="Chi nhánh" prop="shopId">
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
      <el-form-item label="Tên danh mục" prop="name">
        <el-input v-model="formData.name" placeholder="Nhập tên danh mục" />
      </el-form-item>
      <el-form-item label="Ảnh danh mục" prop="picUrl">
        <Materials v-model="formData.picUrl" num="1" type="image" />
      </el-form-item>
      <el-form-item label="Thứ tự hiển thị" prop="sort">
        <el-input-number v-model="formData.sort" controls-position="right" :min="0" />
      </el-form-item>
      <el-form-item label="Trạng thái" prop="status">
        <el-radio-group v-model="formData.status">
          <el-radio
            v-for="dict in getIntDictOptions(DICT_TYPE.COMMON_STATUS)"
            :key="dict.value"
            :label="dict.value"
          >
            {{ statusLabels[dict.value] ?? dict.label }}
          </el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="Mô tả">
        <el-input v-model="formData.description" type="textarea" placeholder="Nhập mô tả danh mục" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="submitForm" type="primary" :disabled="formLoading">Lưu</el-button>
      <el-button @click="dialogVisible = false">Hủy</el-button>
    </template>
  </Dialog>
</template>
<script setup lang="ts" name="ProductCategory">
import { DICT_TYPE, getIntDictOptions } from '@/utils/dict'
import { CommonStatusEnum } from '@/utils/constants'
import * as ProductCategoryApi from '@/api/mall/product/category'
import * as ShopApi from '@/api/mall/store/shop'
const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗
const statusLabels: Record<number, string> = {
  [CommonStatusEnum.ENABLE]: 'Bật',
  [CommonStatusEnum.DISABLE]: 'Tắt'
}

const dialogVisible = ref(false) // 弹窗的是否展示
const dialogTitle = ref('') // 弹窗的标题
const formLoading = ref(false) // 表单的加载中：1）修改时的数据加载；2）提交的按钮禁用
const formType = ref('') // 表单的类型：create - 新增；update - 修改
const formData = ref({
  id: undefined,
  shopId: null,
  name: '',
  picUrl: '',
  status: CommonStatusEnum.ENABLE,
  description: ''
})
const formRules = reactive({
  shopId: [{ required: true, message: 'Chọn chi nhánh', trigger: 'blur' }],
  name: [{ required: true, message: 'Nhập tên danh mục', trigger: 'blur' }],
  sort: [{ required: true, message: 'Nhập thứ tự hiển thị', trigger: 'blur' }],
  status: [{ required: true, message: 'Chọn trạng thái', trigger: 'blur' }]
})
const formRef = ref() // 表单 Ref
const shopList = ref([])

/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  dialogVisible.value = true
  dialogTitle.value = type === 'create' ? 'Thêm danh mục' : 'Sửa danh mục'
  formType.value = type
  getList()
  resetForm()
  // 修改时，设置数据
  if (id) {
    formLoading.value = true
    try {
      formData.value = await ProductCategoryApi.getCategory(id)
    } finally {
      formLoading.value = false
    }
  }
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

const getList = async () => {
  try {
    const data = await ShopApi.getShopList()
    shopList.value = data

  } finally {
    
  }
}
/** 提交表单 */
const emit = defineEmits(['success']) // 定义 success 事件，用于操作成功后的回调
const submitForm = async () => {
  // 校验表单
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  // 提交请求
  formLoading.value = true
  try {
    const data = formData.value as ProductCategoryApi.CategoryVO
    if (formType.value === 'create') {
      await ProductCategoryApi.createCategory(data)
      message.success(t('common.createSuccess'))
    } else {
      await ProductCategoryApi.updateCategory(data)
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
    name: '',
    picUrl: '',
    status: CommonStatusEnum.ENABLE,
    description: ''
  }
  formRef.value?.resetFields()
}


</script>
