<template>
  <div>
    <div v-if="item.event === 'subscribe'">
      <el-tag type="success">Theo dõi</el-tag>
    </div>
    <div v-else-if="item.event === 'unsubscribe'">
      <el-tag type="danger">Bỏ theo dõi</el-tag>
    </div>
    <div v-else-if="item.event === 'CLICK'">
      <el-tag>Bấm menu</el-tag>
      【{{ item.eventKey }}】
    </div>
    <div v-else-if="item.event === 'VIEW'">
      <el-tag>Bấm liên kết menu</el-tag>
      【{{ item.eventKey }}】
    </div>
    <div v-else-if="item.event === 'scancode_waitmsg'">
      <el-tag>Kết quả quét mã</el-tag>
      【{{ item.eventKey }}】
    </div>
    <div v-else-if="item.event === 'scancode_push'">
      <el-tag>Kết quả quét mã</el-tag>
      【{{ item.eventKey }}】
    </div>
    <div v-else-if="item.event === 'pic_sysphoto'">
      <el-tag>Chụp và gửi ảnh</el-tag>
    </div>
    <div v-else-if="item.event === 'pic_photo_or_album'">
      <el-tag>Máy ảnh hoặc album</el-tag>
    </div>
    <div v-else-if="item.event === 'pic_weixin'">
      <el-tag>Album WeChat</el-tag>
    </div>
    <div v-else-if="item.event === 'location_select'">
      <el-tag>Chọn vị trí</el-tag>
    </div>
    <div v-else>
      <el-tag type="danger">Loại sự kiện chưa xác định</el-tag>
    </div>
  </div>
</template>

<script lang="ts" setup>
const props = defineProps<{
  item: any
}>()

const item = ref(props.item)
</script>
