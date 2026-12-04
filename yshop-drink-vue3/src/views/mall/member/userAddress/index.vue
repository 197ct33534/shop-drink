<template>
  <ContentWrap>
    <!-- 搜索工作栏 -->
    <el-form
      class="-mb-15px"
      :model="queryParams"
      ref="queryFormRef"
      :inline="true"
      label-width="auto"
    >
      <el-form-item label="Họ tên" prop="realName">
        <el-input
          v-model="queryParams.realName"
          placeholder="Nhập tên người nhận"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="Điện thoại" prop="phone">
        <el-input
          v-model="queryParams.phone"
          placeholder="Nhập số điện thoại"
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
      <el-table-column label="id" align="center" prop="id" />
      <el-table-column label="Tên người nhận" align="center" prop="realName" />
      <el-table-column label="Số điện thoại" align="center" prop="phone" />
      <el-table-column label="Địa chỉ" align="center" prop="address" />
      <el-table-column label="Địa chỉ chi tiết" align="center" prop="detail" />
      <el-table-column label="Địa chỉ mặc định" align="center" prop="isDefault">
        <template #default="scope">
         <span v-if="scope.row.isDefault == 1">Có</span>
         <span v-else>Không</span>
        </template>
      </el-table-column>
      <el-table-column
        label="Ngày tạo"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="180"
      />
      <el-table-column label="Thao tác" align="center" fixed="right" width="150">
        <template #default="scope">
          <el-button
            link
            type="primary"
            @click="openForm('update', scope.row.id)"
            v-hasPermi="['member:user-address:update']"
          >
            Sửa
          </el-button>
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['member:user-address:delete']"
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
  <UserAddressForm ref="formRef" @success="getList" />
</template>

<script setup lang="ts" name="UserAddress">
import { dateFormatter } from '@/utils/formatTime'
import * as UserAddressApi from '@/api/member/userAddress'
import UserAddressForm from './UserAddressForm.vue'
const message = useMessage() // 消息弹窗
const { t } = useI18n() // 国际化

const loading = ref(true) // 列表的加载中
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  uid: null,
  realName: null,
  phone: null,
  province: null,
  city: null,
  cityId: null,
  district: null,
  detail: null,
  postCode: null,
  longitude: null,
  latitude: null,
  isDefault: null,
  createTime: []
})
const queryFormRef = ref() // 搜索的表单

/** 查询列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await UserAddressApi.getUserAddressPage(queryParams)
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
    await UserAddressApi.deleteUserAddress(id)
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
