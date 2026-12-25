<template>
  <ContentWrap>
    <!-- 搜索工作栏 -->
    <el-form
      class="-mb-15px"
      :model="queryParams"
      ref="queryFormRef"
      :inline="true"
      label-width="100px"
    >
      <el-form-item label="Tên chi nhánh" prop="shopName">
        <el-input
          v-model="queryParams.shopName"
          placeholder="Nhập tên chi nhánh"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="Tên mã giảm giá" prop="title">
        <el-input
          v-model="queryParams.title"
          placeholder="Nhập tên mã giảm giá"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button @click="handleQuery"><Icon icon="ep:search" class="mr-5px" /> Tìm kiếm</el-button>
        <el-button @click="resetQuery"><Icon icon="ep:refresh" class="mr-5px" /> Đặt lại</el-button>
        <el-button type="primary" @click="openForm('create')" v-hasPermi="['coupon::create']">
          <Icon icon="ep:plus" class="mr-5px" /> Thêm mã
        </el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <!-- 列表 -->
  <ContentWrap>
    <el-table v-loading="loading" :data="list">
      <el-table-column label="id" align="center" prop="id" />
      <el-table-column label="Chi nhánh áp dụng" align="center" prop="shopName"  width="150" />
      <el-table-column label="Tên mã giảm giá" align="center" prop="title"  width="150" />
      <el-table-column label="Trạng thái hiển thị" align="center" prop="isSwitch">
        <template #default="scope">
          <span v-if="scope.row.isSwitch == 1">Đang hiển thị</span>
          <span v-else>Đã ẩn</span>
         </template>
      </el-table-column>
      <el-table-column label="Giá trị đơn tối thiểu" align="center" prop="least"  width="150">
        <template #default="scope">{{ formatMoney(scope.row.least, 'VND') }}</template>
      </el-table-column>
      <el-table-column label="Mức giảm" align="center" prop="value"  width="150">
        <template #default="scope">{{ formatMoney(scope.row.value, 'VND') }}</template>
      </el-table-column>
      <el-table-column label="Hình thức áp dụng" align="center" prop="type">
        <template #default="scope">
          <span v-if="scope.row.type == 1">Tự đến lấy</span>
          <span v-else-if="scope.row.type == 2">Giao hàng</span>
          <span v-else>Mọi hình thức</span>
         </template>
      </el-table-column>
      <el-table-column label="Mã đổi" align="center" prop="exchangeCode" />
      <el-table-column label="Đã nhận" align="center" prop="receive" />
      <el-table-column label="Số lượng phát hành" align="center" prop="distribute" />
      <el-table-column label="Giới hạn mỗi khách" align="center" prop="limit" />
      <el-table-column
        label="Bắt đầu"
        align="center"
        prop="startTime"
        :formatter="dateFormatter"
        width="170"
      />
      <el-table-column
        label="Kết thúc"
        align="center"
        prop="endTime"
        :formatter="dateFormatter"
        width="170"
      />
      <el-table-column
        label="Ngày tạo"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="170"
      />

      <el-table-column label="Thao tác" align="center" fixed="right" width="150">
        <template #default="scope">
          <el-button
            link
            type="primary"
            @click="openForm('update', scope.row.id)"
            v-hasPermi="['coupon::update']"
          >
            Sửa
          </el-button>
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['coupon::delete']"
          >
            Xóa
          </el-button>
          <el-button
            link
            type="primary"
            @click="openForm('couponRecord', scope.row.id)"
            v-hasPermi="['coupon::delete']"
          >
            Lịch sử nhận mã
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
  <Form ref="formRef" @success="getList" />
  <OrderRecord ref="formRef5" />
</template>

<script setup lang="ts" name="Coupon">
import { dateFormatter } from '@/utils/formatTime'
import { formatMoney } from '@/utils/formatMoney'
import download from '@/utils/download'
import * as Api from '@/api/mall/coupon/'
import Form from './Form.vue'
import OrderRecord from './user/OrderRecord.vue'
const message = useMessage() // 消息弹窗
const { t } = useI18n() // 国际化

const loading = ref(true) // 列表的加载中
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  shopId: null,
  shopName: null,
  title: null,
  switch: null,
  least: null,
  value: null,
  startTime: [],
  endtIme: [],
  createTime: [],
  weigh: null,
  type: null,
  exchangeCode: null,
  receive: null,
  distribute: null,
  score: null,
  instructions: null,
  image: null,
  limit: null
})
const queryFormRef = ref() // 搜索的表单
const exportLoading = ref(false) // 导出的加载中

/** 查询列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await Api.getCouponPage(queryParams)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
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
const formRef5 = ref()
const openForm = (type: string, id?: number) => {
  if (type == 'couponRecord') {
    formRef5.value.open(type, id)
  }else{
    formRef.value.open(type, id)
  }
  
}

/** 删除按钮操作 */
const handleDelete = async (id: number) => {
  try {
    // 删除的二次确认
    await message.delConfirm()
    // 发起删除
    await Api.deleteCoupon(id)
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
    const data = await Api.exportCoupon(queryParams)
    download.excel(data, 'Ma-giam-gia.xlsx')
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
