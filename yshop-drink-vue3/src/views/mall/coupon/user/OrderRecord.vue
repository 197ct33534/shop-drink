<template>
  <el-drawer v-model="drawer" :title="dialogTitle" size="50%">
    <el-table :data="tableData" style="width: 100%">
      <el-table-column label="id" align="center" prop="id" />
      <el-table-column label="Tên chi nhánh" align="center" prop="shopName" width="150" />
      <el-table-column label="Tên mã giảm giá" align="center" prop="title" width="150" />
      <el-table-column label="Giá trị đơn tối thiểu" align="center" prop="least" width="150">
        <template #default="scope">{{ formatMoney(scope.row.least, 'VND') }}</template>
      </el-table-column>
      <el-table-column label="Mức giảm" align="center" prop="value" width="150">
        <template #default="scope">{{ formatMoney(scope.row.value, 'VND') }}</template>
      </el-table-column>
      <el-table-column label="Hình thức áp dụng" align="center" prop="type">
        <template #default="scope">
          <span v-if="scope.row.type == 1">Tự đến lấy</span>
          <span v-else-if="scope.row.type == 2">Giao hàng</span>
          <span v-else>Mọi hình thức</span>
         </template>
      </el-table-column>
      <el-table-column label="Mã khách hàng" align="center" prop="userId" />
      <el-table-column label="Trạng thái sử dụng" align="center" prop="status">
        <template #default="scope">
          <span v-if="scope.row.status == 1">Đã dùng</span>
          <span v-else>Chưa dùng</span>
         </template>
      </el-table-column>
      <el-table-column
        label="Thời gian nhận mã"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="170"
      />
      <el-table-column label="Thao tác" align="center">
        <template #default="scope">
          <el-button
            link
            type="danger"
            @click="handleDelete(scope.row.id)"
            v-hasPermi="['coupon:user:delete']"
          >
            Xóa
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-drawer>

</template>
<script setup lang="ts">
import * as UserApi from '@/api/mall/coupon/user'
import { dateFormatter } from '@/utils/formatTime'
import { formatMoney } from '@/utils/formatMoney'

const { t } = useI18n() // 国际化
const message = useMessage() // 消息弹窗
const dialogTitle = ref('') // 弹窗的标题
const drawer = ref(false)
const tableData = ref([])
let couponId: number | undefined // mã giảm giá đang xem, dùng để tải lại sau khi xóa
/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  drawer.value = true
  dialogTitle.value = t('action.' + type)
  couponId = id
  getList(id)
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

/** 删除按钮操作 */
const handleDelete = async (id: number) => {
  try {
    // 删除的二次确认
    await message.delConfirm()
    // 发起删除
    await UserApi.deleteUser(id)
    message.success(t('common.delSuccess'))
    // 刷新列表
    getList(couponId)
  } catch {}
}
const getList = async(id) => {
  tableData.value = await UserApi.getUserList(id)
}
</script>
<style scoped>
</style>
