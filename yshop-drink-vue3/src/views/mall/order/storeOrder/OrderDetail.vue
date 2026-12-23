<template>
 <el-drawer v-model="drawer" :title="dialogTitle" size="40%">
    <div>
      <el-descriptions title="Thông tin giao hàng" :column="2" v-if="DetailData.orderType == 'takeout'">
        <el-descriptions-item label="Tên hiển thị">{{ nickname }}</el-descriptions-item>
        <el-descriptions-item label="Người nhận">{{ DetailData.realName }}</el-descriptions-item>
        <el-descriptions-item label="Số điện thoại">{{ DetailData.userPhone }}</el-descriptions-item>
        <el-descriptions-item label="Địa chỉ giao hàng">{{ DetailData.userAddress }}</el-descriptions-item>
      </el-descriptions>
      <el-descriptions title="Chi tiết món" :column="1">
          <el-descriptions-item label="Món">
            <div v-for="(num,k) in addProductMark + 1" :key="k">
              <div v-if="num > 1" style="text-align:center;font-weight:bold;font-size:22px">
                Lần gọi thêm thứ {{ num - 1 }}
              </div>
              <div v-else style="text-align:center;font-weight:bold;font-size:22px">
                Lần gọi món đầu tiên
              </div>
              <table width="100%">
                <tr style="font-weight:bold;height:50px">
                  <td>Ảnh</td>
                  <td>Tên món</td>
                  <td>Đơn giá</td>
                  <td>Số lượng</td>
                  <td>Trạng thái</td>
                </tr>
                <tr  v-for="(val, i ) in product" :key="i" >
                    <td><el-image style="width: 40px; height: 40px" :src="val.image" :fit="fit" /></td>
                    <td>{{ val.title}}</td>
                    <td>{{ formatMoney(val.price, DetailData.currency)}}</td>
                    <td>{{ ' x '+ val.number}}</td>
                    <td>
                      <el-tag  type="success" v-if="val.isOrder==1">Đã in phiếu</el-tag>
                      <el-tag  type="danger" v-else>Chưa in phiếu</el-tag>
                    </td>
                </tr>
              </table>
            </div>
          </el-descriptions-item>
      </el-descriptions>
      <el-descriptions title="Thông tin đơn" :column="2">
        <template #title>
          Thông tin đơn
          <el-tag  type="danger" v-if="DetailData.orderType=='desk'">Tại bàn</el-tag>
          <el-tag  type="danger" v-if="DetailData.orderType=='takeout'">Giao hàng</el-tag>
          <el-tag  type="danger" v-if="DetailData.orderType=='takein'">Tự đến lấy</el-tag>
        </template>
        <el-descriptions-item label="Chi nhánh">{{ DetailData.shopName }}</el-descriptions-item>
        <el-descriptions-item label="Số nhận món">{{ DetailData.numberId }}</el-descriptions-item>
        <el-descriptions-item label="Số bàn">{{ DetailData.deskNumber ? DetailData.deskNumber : '—' }}</el-descriptions-item>
        <el-descriptions-item label="Số khách">{{ DetailData.deskPeople ? DetailData.deskPeople : '—' }}</el-descriptions-item>
        <el-descriptions-item label="Mã đơn">{{ DetailData.orderId }}</el-descriptions-item>
        <el-descriptions-item label="Trạng thái đơn">{{ formatOrderStatus(DetailData.statusStr) }}</el-descriptions-item>
        <el-descriptions-item label="Tổng số món">{{ DetailData.totalNum }}</el-descriptions-item>
        <el-descriptions-item label="Tổng giá món">{{ formatMoney(DetailData.totalPrice, DetailData.currency) }}</el-descriptions-item>
        <el-descriptions-item label="Phí giao hàng">{{ formatMoney(DetailData.payPostage, DetailData.currency) }}</el-descriptions-item>
        <el-descriptions-item label="Giảm qua mã ưu đãi">{{ formatMoney(DetailData.couponPrice, DetailData.currency) }}</el-descriptions-item>
        <el-descriptions-item label="Điểm đã dùng">{{ DetailData.useIntegral }}</el-descriptions-item>
        <el-descriptions-item label="Số tiền phải trả">{{ formatMoney(DetailData.payPrice, DetailData.currency) }}</el-descriptions-item>
        <el-descriptions-item label="Điểm tích lũy">{{ DetailData.gainIntegral }}</el-descriptions-item>
        <el-descriptions-item label="Ngày tạo">{{ formatDate(DetailData.createTime)}}</el-descriptions-item>
        <el-descriptions-item label="Giờ thanh toán">{{ formatDate(DetailData.payTime) }}</el-descriptions-item>
        <el-descriptions-item label="Thanh toán qua">
          <span v-if="DetailData.paid == 1">
           <span v-if="DetailData.payType=='yue'">Thanh toán bằng số dư</span>
           <span v-if="DetailData.payType=='weixin'">WeChat Pay</span>
           <span v-if="DetailData.payType=='alipay'">Alipay</span>
           <span v-if="DetailData.payType=='cash'">Tiền mặt</span>
           <span v-if="DetailData.payType=='bank_transfer'">Chuyển khoản</span>
           <span v-if="DetailData.payType=='vietqr_simulated'">VietQR (mô phỏng)</span>
          </span>
          <span v-else>--</span>
        </el-descriptions-item>
        <el-descriptions-item label="Ghi chú đơn">{{ DetailData.mark }}</el-descriptions-item>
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
import * as StoreOrderApi from '@/api/mall/order/storeOrder'
import { formatMoney } from '@/utils/formatMoney'
import { formatOrderStatus } from './presentation'
import { formatDate } from '@/utils/formatTime'

const { t } = useI18n() // 国际化
const dialogTitle = ref('') // 弹窗的标题
const drawer = ref(false)
const DetailData = ref({})
const nickname = ref('')
const logisticResult = ref({})
const product = ref([])
const addProductMark = ref(0)
/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  drawer.value = true
  dialogTitle.value = t('action.' + type)
  DetailData.value = await StoreOrderApi.getStoreOrder(id)
  nickname.value = DetailData.value.userRespVO?.nickname ?? '—'
  product.value = DetailData.value.storeOrderCartInfoDOList
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

</script>
<style scoped>
</style>
