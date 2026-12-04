<template>
  <Dialog v-model="dialogVisible" :max-height="500" :scroll="true" title="Chi tiết" width="800">
    <el-descriptions :column="1" border>
      <el-descriptions-item label="Mã nhật ký" min-width="120">
        {{ detailData.id }}
      </el-descriptions-item>
      <el-descriptions-item label="Mã truy vết" v-if="detailData.traceId">
        {{ detailData.traceId }}
      </el-descriptions-item>
      <el-descriptions-item label="ID người thực hiện">
        {{ detailData.userId }}
      </el-descriptions-item>
      <el-descriptions-item label="Tên người thực hiện">
        {{ detailData.userName }}
      </el-descriptions-item>
      <el-descriptions-item label="IP người thực hiện">
        {{ detailData.userIp }}
      </el-descriptions-item>
      <el-descriptions-item label="User agent">
        {{ detailData.userAgent }}
      </el-descriptions-item>
      <el-descriptions-item label="Nhóm thao tác">
        {{ detailData.type }}
      </el-descriptions-item>
      <el-descriptions-item label="Tên thao tác">
        {{ detailData.subType }}
      </el-descriptions-item>
      <el-descriptions-item label="Nội dung thao tác">
        {{ detailData.action }}
      </el-descriptions-item>
      <el-descriptions-item v-if="detailData.extra" label="Tham số bổ sung">
        {{ detailData.extra }}
      </el-descriptions-item>
      <el-descriptions-item label="URL yêu cầu">
        {{ detailData.requestMethod }} {{ detailData.requestUrl }}
      </el-descriptions-item>
      <el-descriptions-item label="Thời điểm thao tác">
        {{ formatDate(detailData.createTime) }}
      </el-descriptions-item>
      <el-descriptions-item label="Mã nghiệp vụ">
        {{ detailData.bizId }}
      </el-descriptions-item>
    </el-descriptions>
  </Dialog>
</template>
<script lang="ts" setup>
import { formatDate } from '@/utils/formatTime'
import * as OperateLogApi from '@/api/system/operatelog'

defineOptions({ name: 'SystemOperateLogDetail' })

const dialogVisible = ref(false) // 弹窗的是否展示
const detailLoading = ref(false) // 表单的加载中
const detailData = ref({} as OperateLogApi.OperateLogVO) // 详情数据

/** 打开弹窗 */
const open = async (data: OperateLogApi.OperateLogVO) => {
  dialogVisible.value = true
  // 设置数据
  detailLoading.value = true
  try {
    detailData.value = data
  } finally {
    detailLoading.value = false
  }
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗
</script>
