<template>
  <ContentWrap>
    <!-- Bộ lọc -->
    <el-form
      class="-mb-15px"
      :model="queryParams"
      ref="queryFormRef"
      :inline="true"
      label-width="68px"
    >
      <el-form-item label="Chi nhánh" prop="shopName">
        <el-input
          v-model="queryParams.shopName"
          placeholder="Nhập tên chi nhánh"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button @click="handleQuery"><Icon icon="ep:search" class="mr-5px" /> Tìm kiếm</el-button>
        <el-button @click="resetQuery"><Icon icon="ep:refresh" class="mr-5px" /> Đặt lại</el-button>
        <el-button type="primary" @click="openForm('create')" v-hasPermi="['shop:ads:create']">
          <Icon icon="ep:plus" class="mr-5px" /> Thêm ảnh
        </el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <!-- 列表 -->
  <ContentWrap>
    <el-table v-loading="loading" :data="list">
      <el-table-column label="id" align="center" prop="id" />
      <el-table-column label="Ảnh quảng cáo" align="center" prop="image">
        <template #default="scope">
          <el-image style="width: 100px; height: 100px" :src="scope.row.image"  />
        </template>
      </el-table-column>
      <el-table-column label="Trạng thái" align="center" prop="isSwitch">
        <template #default="scope">
         <span v-if="scope.row.isSwitch == 1">Bật</span>
         <span v-else>Tắt</span>
        </template>
      </el-table-column>
      <el-table-column label="Thứ tự hiển thị" align="center" prop="weigh" />
      <el-table-column label="Chi nhánh hiển thị" align="center" prop="shopName" />
      <el-table-column
        label="Ngày tạo"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
      />
      <el-table-column label="Thao tác" align="center">
        <template #default="scope">
          <el-button
            link
            type="primary"
            @click="openForm('update', scope.row.id)"
            v-hasPermi="['shop:ads:update']"
          >
            Sửa
          </el-button>
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['shop:ads:delete']"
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
  <AdsForm ref="formRef" @success="getList" />
</template>

<script setup lang="ts" name="ShopAds">
import { dateFormatter } from '@/utils/formatTime'
import download from '@/utils/download'
import * as AdsApi from '@/api/mall/shop/ads'
import AdsForm from './AdsForm.vue'
const message = useMessage() // 消息弹窗
const { t } = useI18n() // 国际化

const loading = ref(true) // 列表的加载中
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  shopName: null
})
const queryFormRef = ref() // Tìm kiếm的表单
const exportLoading = ref(false) // 导出的加载中

/** 查询列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await AdsApi.getAdsPage(queryParams)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

/** Tìm kiếm按钮Thao tác */
const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

/** Đặt lại按钮Thao tác */
const resetQuery = () => {
  queryFormRef.value.resetFields()
  handleQuery()
}

/** 添加/修改Thao tác */
const formRef = ref()
const openForm = (type: string, id?: number) => {
  formRef.value.open(type, id)
}

/** Xóa按钮Thao tác */
const handleDelete = async (id: number) => {
  try {
    // Xóa的二次确认
    await message.delConfirm()
    // 发起Xóa
    await AdsApi.deleteAds(id)
    message.success(t('common.delSuccess'))
    // 刷新列表
    await getList()
  } catch {}
}

/** 导出按钮Thao tác */
const handleExport = async () => {
  try {
    // 导出的二次确认
    await message.exportConfirm()
    // 发起导出
    exportLoading.value = true
    const data = await AdsApi.exportAds(queryParams)
    download.excel(data, 'anh-quang-cao.xlsx')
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
