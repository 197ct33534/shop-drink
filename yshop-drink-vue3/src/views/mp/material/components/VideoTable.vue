<template>
  <el-table :data="props.list" stripe border v-loading="props.loading" style="margin-top: 10px">
    <el-table-column label="Mã" align="center" prop="mediaId" />
    <el-table-column label="Tên tệp" align="center" prop="name" />
    <el-table-column label="Tiêu đề" align="center" prop="title" />
    <el-table-column label="Giới thiệu" align="center" prop="introduction" />
    <el-table-column label="Video" align="center">
      <template #default="scope">
        <WxVideoPlayer v-if="scope.row.url" :url="scope.row.url" />
      </template>
    </el-table-column>
    <el-table-column
      label="Thời điểm tải lên"
      align="center"
      :formatter="dateFormatter"
      prop="createTime"
      width="180"
    >
      <template #default="scope">
        <span>{{ scope.row.createTime }}</span>
      </template>
    </el-table-column>
    <el-table-column label="Thao tác" align="center" fixed="right">
      <template #default="scope">
        <el-button type="primary" link @click="handleDownload(scope.row.url)">
          <Icon icon="ep:download" />Tải xuống
        </el-button>
        <el-button
          type="primary"
          link
          @click="emit('delete', scope.row.id)"
          v-hasPermi="['mp:material:delete']"
        >
          <Icon icon="ep:delete" />Xóa
        </el-button>
      </template>
    </el-table-column>
  </el-table>
</template>

<script lang="ts" setup>
import WxVideoPlayer from '@/views/mp/components/wx-video-play'
import { dateFormatter } from '@/utils/formatTime'

const props = defineProps<{
  list: any[]
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'delete', v: number)
  (e: 'download', v: string)
}>()

// 下载文件
const handleDownload = (url: string) => {
  window.open(url, '_blank')
}
</script>
