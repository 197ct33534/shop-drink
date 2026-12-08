<template>
  <Dialog v-model="dialogVisible" :max-height="500" :scroll="true" title="Chi tiết" width="800">
    <el-descriptions :column="1" border>
      <el-descriptions-item label="Mã nhật ký" min-width="120">
        {{ detailData.id }}
      </el-descriptions-item>
      <el-descriptions-item label="Mã truy vết">
        {{ detailData.traceId }}
      </el-descriptions-item>
      <el-descriptions-item label="Tên ứng dụng">
        {{ detailData.applicationName }}
      </el-descriptions-item>
      <el-descriptions-item label="Thông tin người dùng">
        {{ detailData.userId }}
        <dict-tag :type="DICT_TYPE.USER_TYPE" :value="detailData.userType" />
      </el-descriptions-item>
      <el-descriptions-item label="IP người dùng">
        {{ detailData.userIp }}
      </el-descriptions-item>
      <el-descriptions-item label="User agent">
        {{ detailData.userAgent }}
      </el-descriptions-item>
      <el-descriptions-item label="Thông tin yêu cầu">
        {{ detailData.requestMethod }} {{ detailData.requestUrl }}
      </el-descriptions-item>
      <el-descriptions-item label="Tham số yêu cầu">
        {{ detailData.requestParams }}
      </el-descriptions-item>
      <el-descriptions-item label="Kết quả yêu cầu">
        {{ detailData.responseBody }}
      </el-descriptions-item>
      <el-descriptions-item label="Thời gian yêu cầu">
        {{ formatDate(detailData.beginTime) }} ~ {{ formatDate(detailData.endTime) }}
      </el-descriptions-item>
      <el-descriptions-item label="Thời lượng yêu cầu">{{ detailData.duration }} ms</el-descriptions-item>
      <el-descriptions-item label="Kết quả">
        <div v-if="detailData.resultCode === 0">Thành công</div>
        <div v-else-if="detailData.resultCode > 0">
          Thất bại | {{ detailData.resultCode }} | {{ detailData.resultMsg }}
        </div>
      </el-descriptions-item>
      <el-descriptions-item label="Phân hệ">
        {{ detailData.operateModule }}
      </el-descriptions-item>
      <el-descriptions-item label="Tên thao tác">
        {{ detailData.operateName }}
      </el-descriptions-item>
      <el-descriptions-item label="Loại thao tác">
        <dict-tag :type="DICT_TYPE.INFRA_OPERATE_TYPE" :value="detailData.operateType" />
      </el-descriptions-item>
    </el-descriptions>
  </Dialog>
</template>

<script lang="ts" setup>
import { DICT_TYPE } from '@/utils/dict'
import { formatDate } from '@/utils/formatTime'
import * as ApiAccessLog from '@/api/infra/apiAccessLog'

defineOptions({ name: 'ApiAccessLogDetail' })

const dialogVisible = ref(false) // 弹窗的是否展示
const detailLoading = ref(false) // 表单地加载中
const detailData = ref({} as ApiAccessLog.ApiAccessLogVO) // 详情数据

/** 打开弹窗 */
const open = async (data: ApiAccessLog.ApiAccessLogVO) => {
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
