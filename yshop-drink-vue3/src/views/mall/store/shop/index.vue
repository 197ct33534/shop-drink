<template>
  <ContentWrap>
    <!-- 搜索工作栏 -->
    <el-form
      class="-mb-15px"
      :model="queryParams"
      ref="queryFormRef"
      :inline="true"
      label-width="68px"
    >
      <el-form-item label="Tên chi nhánh" prop="name">
        <el-input
          v-model="queryParams.name"
          placeholder="Nhập Tên chi nhánh"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="Số điện thoại" prop="mobile">
        <el-input
          v-model="queryParams.mobile"
          placeholder="Nhập Số điện thoại"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button @click="handleQuery"><Icon icon="ep:search" class="mr-5px" /> Tìm kiếm</el-button>
        <el-button @click="resetQuery"><Icon icon="ep:refresh" class="mr-5px" /> Đặt lại</el-button>
        <el-button type="primary" @click="openForm('create')" v-hasPermi="['store:shop:create']">
          <Icon icon="ep:plus" class="mr-5px" /> Thêm mới
        </el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <!-- 列表 -->
  <ContentWrap>
    <el-table v-loading="loading" :data="list">
      <el-table-column label="id" align="center" prop="id" />
      <el-table-column label="Tên chi nhánh" align="center" prop="name" width="150" />
      <el-table-column label="Số điện thoại" align="center" prop="mobile" width="150" />
      <el-table-column label="Ảnh chi nhánh" align="center" prop="image" width="150">
        <template #default="scope">
          <el-image style="width: 100px; height: 100px" :src="scope.row.image"  />
        </template>
      </el-table-column>
      <el-table-column label="Kinh độ" align="center" prop="lng" width="150" />
      <el-table-column label="Vĩ độ" align="center" prop="lat"  width="150" />
      <el-table-column label="Bán kính giao hàng" align="center" prop="distance" width="150">
        <template #default="scope">
          <span v-if="scope.row.distance == 0">
            Dùng tại quán
          </span>
          <span v-else>
            {{ scope.row.distance }} km
          </span>
        </template>
      </el-table-column>
      <el-table-column label="Đơn tối thiểu" align="center" prop="minPrice">
        <template #default="scope">
          {{ formatMoney(scope.row.minPrice, scope.row.currency ?? 'VND') }}
        </template>
      </el-table-column>
      <el-table-column label="Phí giao hàng" align="center" prop="deliveryPrice">
        <template #default="scope">
          {{ formatMoney(scope.row.deliveryPrice, scope.row.currency ?? 'VND') }}
        </template>
      </el-table-column>
      <el-table-column label="Hoạt động" align="center" prop="status">
        <template #default="scope">
          <span v-if="scope.row.status == 1">Có</span>
          <span v-else>Không</span>
         </template>
      </el-table-column>
      <el-table-column
        label="Giờ mở cửa"
        align="center"
        prop="startTime"
        :formatter="dateFormatter2"
        width="150"
      />
      <el-table-column
        label="Giờ đóng cửa"
        align="center"
        prop="endTime"
        :formatter="dateFormatter2"
        width="150"
      />
      <el-table-column
        label="Ngày tạo"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="170"
      />
      <el-table-column label="Thao tác" align="center" fixed="right" width="340">
        <template #default="scope">
          <el-button
            v-hasPermi="['store:shop:query']"
            link
            type="primary"
            @click="tableDialogRef?.open({ id: scope.row.id, name: scope.row.name })"
          >
            Bàn &amp; QR
          </el-button>
          <el-button
            v-hasPermi="['store:shop:update']"
            link
            type="primary"
            @click="hoursDialogRef?.open({ id: scope.row.id, name: scope.row.name })"
          >
            Giờ bán
          </el-button>
          <el-button
            v-hasPermi="['store:shop:query']"
            link
            type="primary"
            @click="policyDialogRef?.open({ id: scope.row.id, name: scope.row.name })"
          >
            Chính sách
          </el-button>
          <el-button
            link
            type="primary"
            @click="openForm('update', scope.row.id)"
            v-hasPermi="['store:shop:update']"
          >
            Sửa
          </el-button>
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['store:shop:delete']"
          >
            Xóa
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <!-- 分页 -->
    <Pagination
      :total="total"
      v-model:page="queryParams.pageNo"
      v-model:limit="queryParams.pageSize"
      @pagination="getList"
    />
  </ContentWrap>

  <!-- 表单弹窗：添加/修改 -->
  <ShopForm ref="formRef" @success="getList" />
  <ShopHoursDialog ref="hoursDialogRef" />
  <ShopPolicyDialog ref="policyDialogRef" :can-edit="checkPermi(['store:shop:update'])" />
  <ShopTableDialog ref="tableDialogRef" :can-edit="checkPermi(['store:shop:update'])" />
</template>

<script setup lang="ts" name="StoreShop">
import { dateFormatter, dateFormatter2 } from '@/utils/formatTime'
import { formatMoney } from '@/utils/formatMoney'
import download from '@/utils/download'
import { checkPermi } from '@/utils/permission'
import * as ShopApi from '@/api/mall/store/shop'
import ShopForm from './ShopForm.vue'
import ShopHoursDialog from './ShopHoursDialog.vue'
import ShopPolicyDialog from './ShopPolicyDialog.vue'
import ShopTableDialog from './ShopTableDialog.vue'
const message = useMessage() // 消息弹窗
const { t } = useI18n() // 国际化

const loading = ref(true) // 列表的加载中
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: null,
  mobile: null,
  image: null,
  images: null,
  address: null,
  addressMap: null,
  lng: null,
  lat: null,
  distance: null,
  minPrice: null,
  deliveryPrice: null,
  notice: null,
  status: null,
  adminId: null,
  uniprintId: null,
  createTime: [],
  startTime: [],
  endTime: []
})
const queryFormRef = ref() // Tìm kiếm的表单
const exportLoading = ref(false) // 导出的加载中
const hoursDialogRef = ref<InstanceType<typeof ShopHoursDialog>>()
const policyDialogRef = ref<InstanceType<typeof ShopPolicyDialog>>()
const tableDialogRef = ref<InstanceType<typeof ShopTableDialog>>()

/** 查询列表 */
let latestRequest = 0
const getList = async () => {
  const request = ++latestRequest
  loading.value = true
  try {
    const data = await ShopApi.getShopPage(queryParams)
    if (request !== latestRequest) return // bỏ kết quả của lần tìm cũ về trễ
    list.value = data.list
    total.value = data.total
  } finally {
    if (request === latestRequest) loading.value = false
  }
}

/** 搜索按钮操作 */
const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

/** 重置按钮操作 */
const resetQuery = () => {
  queryFormRef.value.resetFields()
  handleQuery()
}

/** 添加/修改操作 */
const formRef = ref()
const openForm = (type: string, id?: number) => {
  formRef.value.open(type, id)
}

/** 删除按钮操作 */
const handleDelete = async (id: number) => {
  try {
    // 删除的二次确认
    await message.delConfirm()
    // 发起删除
    await ShopApi.deleteShop(id)
    message.success(t('common.delSuccess'))
    // 刷新列表
    await getList()
  } catch {}
}

/** 导出按钮操作 */
const handleExport = async () => {
  try {
    // 导出的二次确认
    await message.exportConfirm()
    // 发起导出
    exportLoading.value = true
    const data = await ShopApi.exportShop(queryParams)
    download.excel(data, 'danh-sach-chi-nhanh.xlsx')
  } catch {
  } finally {
    exportLoading.value = false
  }
}

/** 初始化 **/
onMounted(() => {
  getList()
})
</script>
