<template>
 <el-drawer v-model="drawer" :title="dialogTitle" size="40%">
    <div>
      <el-descriptions title="Thông tin nhận hàng" :column="2">
        <el-descriptions-item label="Tên hiển thị">{{ nickname }}</el-descriptions-item>
        <el-descriptions-item label="Người nhận">{{ DetailData.customerName }}</el-descriptions-item>
        <el-descriptions-item label="Số điện thoại">{{ DetailData.customerPhone }}</el-descriptions-item>
        <el-descriptions-item label="Địa chỉ nhận hàng">{{ DetailData.customerAddress }}</el-descriptions-item>
      </el-descriptions>
      <el-descriptions title="Chi tiết quà" :column="2">
        <el-descriptions-item label="Ảnh quà">
          <el-image style="width: 40px; height: 40px" :src="product.image" :fit="fit" />
        </el-descriptions-item>
        <el-descriptions-item label="Tên quà">{{ product.title }}</el-descriptions-item>
        <el-descriptions-item label="Điểm cần đổi">{{ product.score }} điểm</el-descriptions-item>
      </el-descriptions>
      <el-descriptions title="Thông tin đơn" :column="2">
        <el-descriptions-item label="Mã đơn">{{ DetailData.orderId }}</el-descriptions-item>
        <el-descriptions-item label="Số lượng">{{ DetailData.number }}</el-descriptions-item>
        <el-descriptions-item label="Điểm đã dùng">{{ DetailData.totalScore }}</el-descriptions-item>
        <el-descriptions-item label="Đã trừ điểm">
           <span v-if="DetailData.havePaid == 0" style="color:#F56C6C">Chưa</span>
           <span v-if="DetailData.havePaid == 1" style="color:#409EFF">Rồi</span>
        </el-descriptions-item>
        <el-descriptions-item label="Đã gửi hàng">
           <span v-if="DetailData.haveDelivered == 0" style="color:#F56C6C">Chưa</span>
           <span v-if="DetailData.haveDelivered == 1" style="color:#409EFF">Rồi</span>
        </el-descriptions-item>
        <el-descriptions-item label="Đã nhận hàng">
           <span v-if="DetailData.haveReceived == 0" style="color:#F56C6C">Chưa</span>
           <span v-if="DetailData.haveReceived == 1" style="color:#409EFF">Rồi</span>
        </el-descriptions-item>
        <el-descriptions-item label="ip">{{ DetailData.ip }}</el-descriptions-item>
        <el-descriptions-item label="Ngày tạo">{{ formatDate(DetailData.createTime)}}</el-descriptions-item>
      </el-descriptions>
      <el-descriptions title="Thông tin vận chuyển" :column="2">
        <el-descriptions-item label="Đơn vị vận chuyển">{{ DetailData.expressCompany }}</el-descriptions-item>
        <el-descriptions-item label="Mã vận đơn">
          {{ DetailData.expressNumber }} 
          <el-button type="primary" @click="getLogistic(DetailData.expressSn,DetailData.expressNumber)">Tra cứu vận đơn</el-button>
        </el-descriptions-item>
      </el-descriptions>
      <el-timeline>
        <el-timeline-item
          v-for="(activity, index) in logisticResult"
          :key="index"
          :timestamp="activity.acceptTime"
        >
          {{ activity.acceptStation }}
        </el-timeline-item>
      </el-timeline>
    </div>
  </el-drawer>
</template>
<script setup lang="ts">
import * as OrderApi from '@/api/score/order'
import { formatDate } from '@/utils/formatTime'

const { t } = useI18n() // 国际化
const dialogTitle = ref('') // 弹窗的标题
const drawer = ref(false)
const DetailData = ref({})
const nickname = ref('')
const logisticResult = ref({})
const product = ref({})
/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  drawer.value = true
  dialogTitle.value = t('action.' + type)
  let data  = await OrderApi.getOrder(id)
  DetailData.value = data
  nickname.value = DetailData.value.userRespVO.nickname
  product.value = data.scoreProductRespVO
  console.log('aa:',product.value )
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

const getLogistic = async(deliverySn,deliveryId) => {
  const res  = await OrderApi.getLogistic(deliverySn, deliveryId)
  if (res.success == "false") {
    message.error(res.reason)
  }
  logisticResult.value = res.traces
}
</script>
<style scoped>
</style>