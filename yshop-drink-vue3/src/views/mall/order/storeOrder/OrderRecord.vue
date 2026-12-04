<template>
  <el-drawer v-model="drawer" :title="dialogTitle" size="40%">
    <el-table :data="tableData" style="width: 100%">
      <el-table-column prop="oid" label="ID đơn" width="180" />
      <el-table-column prop="changeMessage" label="Lịch sử thao tác" min-width="180">
        <template #default="{ row }">{{ formatOrderHistory(row.changeMessage) }}</template>
      </el-table-column>
      <el-table-column prop="changeTime" :formatter="dateFormatter" label="Thời điểm thao tác" />
    </el-table>
  </el-drawer>

</template>
<script setup lang="ts">
import * as StoreOrderApi from '@/api/mall/order/storeOrder'
import { dateFormatter } from '@/utils/formatTime'
import { formatOrderHistory } from './presentation'

const { t } = useI18n() // 国际化
const dialogTitle = ref('') // 弹窗的标题
const drawer = ref(false)
const tableData = ref([])
/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  drawer.value = true
  dialogTitle.value = t('action.' + type)
  tableData.value = await StoreOrderApi.getStoreOrderRecordList(id)
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗
</script>
<style scoped>
</style>
