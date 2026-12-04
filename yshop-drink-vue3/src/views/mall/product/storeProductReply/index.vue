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
      <el-form-item label="Biệt danh" prop="nickname">
        <el-input
          v-model="queryParams.nickname"
          placeholder="Nhập biệt danh khách hàng"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button @click="handleQuery"><Icon icon="ep:search" class="mr-5px" /> Tìm kiếm</el-button>
        <el-button @click="resetQuery"><Icon icon="ep:refresh" class="mr-5px" /> Đặt lại</el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <!-- 列表 -->
  <ContentWrap>
    <el-table v-loading="loading" :data="list">
      <el-table-column label="Mã đánh giá" align="center" prop="id" />
      <el-table-column label="Biệt danh" align="center" prop="nickname" />
      <el-table-column label="Ảnh đại diện" align="center" prop="avatar" />
      <el-table-column label="Điểm sản phẩm" align="center" prop="productScore" />
      <el-table-column label="Điểm dịch vụ" align="center" prop="serviceScore" />
      <el-table-column label="Nội dung đánh giá" align="center" prop="comment" />
      <el-table-column
        label="Thời gian đánh giá"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
      />
      <el-table-column label="Phản hồi của cửa hàng" align="center" prop="merchantReplyContent" />
      <el-table-column
        label="Thời gian phản hồi"
        align="center"
        prop="merchantReplyTime"
        :formatter="dateFormatter"
      />
      <el-table-column label="Thao tác" align="center">
        <template #default="scope">
          <el-button
            link
            type="primary"
            @click="openForm('update', scope.row.id)"
            v-hasPermi="['product:store-product-reply:update']"
          >
            Phản hồi
          </el-button>
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['product:store-product-reply:delete']"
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

</template>

<script setup lang="ts" name="StoreProductReply">
import { dateFormatter } from '@/utils/formatTime'
import * as StoreProductReplyApi from '@/api/mall/product/storeProductReply'
const message = useMessage() // 消息弹窗
const { t } = useI18n() // 国际化

const loading = ref(true) // 列表的加载中
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  nickname: ""
})
const queryFormRef = ref() // 搜索的表

/** 查询列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await StoreProductReplyApi.getStoreProductReplyPage(queryParams)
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
const openForm = (type: string, id?: number) => {
  formRef.value.open(type, id)
}

/** 删除按钮操作 */
const handleDelete = async (id: number) => {
  try {
    // 删除的二次确认
    await message.delConfirm()
    // 发起删除
    await StoreProductReplyApi.deleteStoreProductReply(id)
    message.success(t('common.delSuccess'))
    // 刷新列表
    await getList()
  } catch {}
}


/** 初始化 **/
onMounted(() => {
  getList()
})
</script>
