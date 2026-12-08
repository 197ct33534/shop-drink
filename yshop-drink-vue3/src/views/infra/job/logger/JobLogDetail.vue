<template>
  <Dialog v-model="dialogVisible" title="Chi tiết tác vụ" width="700px">
    <el-descriptions :column="1" border>
      <el-descriptions-item label="Mã nhật ký" min-width="60">
        {{ detailData.id }}
      </el-descriptions-item>
      <el-descriptions-item label="Mã tác vụ">
        {{ detailData.jobId }}
      </el-descriptions-item>
      <el-descriptions-item label="Tên trình xử lý">
        {{ detailData.handlerName }}
      </el-descriptions-item>
      <el-descriptions-item label="Tham số trình xử lý">
        {{ detailData.handlerParam }}
      </el-descriptions-item>
      <el-descriptions-item label="Lần chạy">
        {{ detailData.executeIndex }}
      </el-descriptions-item>
      <el-descriptions-item label="Thời gian chạy">
        {{ formatDate(detailData.beginTime) + ' ~ ' + formatDate(detailData.endTime) }}
      </el-descriptions-item>
      <el-descriptions-item label="Thời lượng">
        {{ detailData.duration + ' ms' }}
      </el-descriptions-item>
      <el-descriptions-item label="Trạng thái tác vụ">
        <dict-tag :type="DICT_TYPE.INFRA_JOB_LOG_STATUS" :value="detailData.status" />
      </el-descriptions-item>
      <el-descriptions-item label="Kết quả chạy">
        {{ detailData.duration + ' result' }}
      </el-descriptions-item>
    </el-descriptions>
  </Dialog>
</template>
<script lang="ts" setup>
import { DICT_TYPE } from '@/utils/dict'
import { formatDate } from '@/utils/formatTime'
import * as JobLogApi from '@/api/infra/jobLog'

defineOptions({ name: 'JobLogDetail' })

const dialogVisible = ref(false) // 弹窗的是否展示
const detailLoading = ref(false) // 表单的加载中
const detailData = ref({} as JobLogApi.JobLogVO) // 详情数据

/** 打开弹窗 */
const open = async (id: number) => {
  dialogVisible.value = true
  // 查看，设置数据
  if (id) {
    detailLoading.value = true
    try {
      detailData.value = await JobLogApi.getJobLog(id)
    } finally {
      detailLoading.value = false
    }
  }
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗
</script>
