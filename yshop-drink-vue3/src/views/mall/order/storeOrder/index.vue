<template>
   <section class="desk-workspace">
    <div class="desk-tabs">
    <el-tabs v-model="activeName"  @tab-click="handleClick">
      <el-tab-pane v-if="counterShops.length" label="Bán tại quầy" name="guest-counter" />
      <el-tab-pane label="Sơ đồ bàn" name="guest-tables" />
      <el-tab-pane label="Đơn chưa thanh toán" name="guest-unpaid" />
      <el-tab-pane label="Lịch sử đơn" name="guest-history" />
      <el-tab-pane v-if="canViewDelivery" label="Đơn giao hàng mô phỏng" name="guest-delivery" />
      <el-tab-pane v-if="canViewCashShift" label="Đối soát ca" name="guest-cash-shift" />
      <el-tab-pane v-if="canViewVietQrReview" :label="pendingTransfers ? `Ngoại lệ VietQR (${pendingTransfers})` : 'Ngoại lệ VietQR'" name="guest-vietqr-review" />
      <template v-if="memberOrdersEnabled">
        <el-tab-pane label="Tất cả đơn" name=""/>
        <el-tab-pane label="Đơn giao hàng" name="takeout"/>
        <el-tab-pane label="Đơn tự đến lấy" name="takein"/>
      </template>
    </el-tabs>
    </div>
  <CounterSale v-if="activeName === 'guest-counter' && counterShops.length" :shops="counterShops" :start-at="counterTable" @started="counterTable = undefined" @open-shift="activeName = 'guest-cash-shift'" />
  <DeskTables v-else-if="activeName === 'guest-tables'" :counter-shops="counterShops" @sell="sellAt" />
  <GuestDeskOrders v-else-if="activeName === 'guest-unpaid'" key="guest-unpaid" />
  <GuestDeskOrders v-else-if="activeName === 'guest-history'" key="guest-history" history />
  <GuestDeliveryOrders v-else-if="activeName === 'guest-delivery' && canViewDelivery" />
  <template v-else-if="activeName === 'guest-cash-shift' && canViewCashShift">
    <CashShiftPanel />
    <GuestCashShift />
  </template>
  <GuestVietQrReview v-else-if="activeName === 'guest-vietqr-review' && canViewVietQrReview" :payos="payosEnabled || !vietQrEnabled" @changed="loadVietQrStatus" />
  <template v-else>
  <ContentWrap>
    <el-form-item label="Trạng thái đơn" >
      <el-radio-group v-model="orderStatus" size="large"  fill="#DC143C" @change="queryOrderStatus">
        <el-radio-button label="">Tất cả</el-radio-button>
        <el-radio-button label="0">Chưa thanh toán</el-radio-button>
        <el-radio-button label="1">Chờ xử lý</el-radio-button>
        <el-radio-button label="2">Chờ nhận món</el-radio-button>
        <el-radio-button label="4">Đã hoàn tất</el-radio-button>
        <!-- <el-radio-button label="4">交易完成</el-radio-button> -->
        <el-radio-button label="5">Đơn hoàn tiền</el-radio-button>
        <el-radio-button label="6">Đã xóa</el-radio-button>
      </el-radio-group>
    </el-form-item>
     <el-form-item label="Phương thức thanh toán" >
      <el-radio-group v-model="payStatus" size="large"  fill="#FF1493" @change="queryPayStatus">
        <el-radio-button label="">Tất cả</el-radio-button>
        <el-radio-button label="cash">Tiền mặt</el-radio-button>
        <el-radio-button label="bank_transfer">Chuyển khoản</el-radio-button>
        <el-radio-button label="mixed">Nhiều phương thức</el-radio-button>
        <el-radio-button v-if="vietQrEnabled" label="vietqr_simulated">VietQR (mô phỏng)</el-radio-button>
      </el-radio-group>
    </el-form-item>
  </ContentWrap>
  <ContentWrap>
    <!-- 搜索工作栏 -->
    <el-form
      class="-mb-15px"
      :model="queryParams"
      ref="queryFormRef"
      :inline="true"
      label-width="112px"
    >
      <el-form-item label="Mã đơn" prop="orderId">
        <el-input
          v-model="queryParams.orderId"
          placeholder="Nhập mã đơn"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="Tên khách hàng" prop="realName">
        <el-input
          v-model="queryParams.realName"
          placeholder="Nhập tên khách hàng"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="Số điện thoại" prop="userPhone">
        <el-input
          v-model="queryParams.userPhone"
          placeholder="Nhập số điện thoại"
          clearable
          @keyup.enter="handleQuery"
          class="!w-240px"
        />
      </el-form-item>

      <el-form-item label="Ngày tạo" prop="createTime">
        <el-date-picker
          v-model="queryParams.createTime"
          value-format="YYYY-MM-DD HH:mm:ss"
          type="daterange"
          start-placeholder="Từ ngày"
          end-placeholder="Đến ngày"
          :default-time="[new Date(2000, 0, 1, 0, 0, 0), new Date(2000, 0, 1, 23, 59, 59)]"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item label="Ngày thu tiền" prop="payTime">
        <el-date-picker
          v-model="queryParams.payTime"
          value-format="YYYY-MM-DD HH:mm:ss"
          type="daterange"
          start-placeholder="Từ ngày"
          end-placeholder="Đến ngày"
          :default-time="[new Date(2000, 0, 1, 0, 0, 0), new Date(2000, 0, 1, 23, 59, 59)]"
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
    <el-table v-loading="loading" :data="list" style="width: 100%">
      <el-table-column label="ID" align="center" prop="id" />
      <el-table-column label="Chi nhánh" align="center" prop="shopName" width="100" />
      <el-table-column label="Số nhận món" align="center" prop="numberId" />
      <el-table-column label="Số bàn" align="center" prop="deskNumber" />
      <el-table-column label="Mã đơn" align="center" prop="orderId" width="240">
        <template #default="scope">
          <span>
            <el-tag class="ml-2" type="danger" v-if="scope.row.orderType=='desk'">Tại bàn</el-tag>
            <el-tag class="ml-2" type="danger" v-if="scope.row.orderType=='takeout'">Giao hàng</el-tag>
            <el-tag class="ml-2" type="danger" v-if="scope.row.orderType=='takein'">Tự đến lấy</el-tag>
           {{ scope.row.orderId }}</span>
        </template>
      </el-table-column>
      <el-table-column label="ID và tên hiển thị" align="center"  width="120" >
        <template #default="scope">
          <span>{{ scope.row.uid }}|{{ scope.row.userRespVO ? scope.row.userRespVO.nickname : '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="Tên và số điện thoại" align="center" prop="realName" width="150">
        <template #default="scope">
          <span v-if="scope.row.orderType == 'takeout'">{{ scope.row.realName }}|{{ scope.row.userPhone }}</span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="Món đã gọi" align="center" prop="userAddress" width="350">
        <template #default="scope">
          <div class="tabBox" v-for="(val, i ) in scope.row.storeOrderCartInfoDOList" :key="i">
              <div class="tabBox_img">
                  <img :src="val.image" />
              </div>
              <span class="tabBox_tit">{{ val.spec ? val.title + ' - ' + val.spec : val.title }}</span>
              <span class="tabBox_pice">{{ formatMoney(val.price, scope.row.currency) + ' × ' + val.number}}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="Đã thanh toán" align="center" min-width="165">
        <template #default="scope">
         <span v-if="scope.row.paid == 1">{{ formatMoney(scope.row.payPrice, scope.row.currency) }}</span>
         <span v-else>Chưa thanh toán</span>
        </template>
      </el-table-column>
      <el-table-column label="Thanh toán qua" align="center" min-width="135">
        <template #default="scope">
          <span v-if="scope.row.paid == 1">{{ formatPayType(scope.row.payType) }}</span>
          <span v-else></span>
        </template>
      </el-table-column>
      <el-table-column label="Hình thức nhận món" align="center" min-width="140">
        <template #default="scope">
           <span v-if="scope.row.orderType=='desk'">Tại bàn</span>
           <span v-if="scope.row.orderType=='takeout'">Giao hàng</span>
           <span v-if="scope.row.orderType=='takein'">Tự đến lấy</span>
        </template>
      </el-table-column>
      <el-table-column
        label="Giờ hẹn lấy món"
        align="center"
        prop="getTime"
        :formatter="dateFormatter"
        width="120"
      />
      <el-table-column
        label="Giờ thanh toán"
        align="center"
        prop="payTime"
        :formatter="dateFormatter"
        width="120"
      />
      <el-table-column label="Trạng thái đơn" align="center" prop="statusStr" min-width="140">
        <template #default="{ row }">{{ formatOrderStatus(row.statusStr) }}</template>
      </el-table-column>
      <el-table-column
        label="Ngày tạo"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="120"
      />
      <el-table-column label="Thao tác" align="center" fixed="right" width="230">
        <template #default="scope">
          <div class="flex justify-center items-center">
          <el-button
            v-if="isMemberOrder(scope.row) && scope.row.statusStr == '未支付'"
            link
            type="primary"
            @click="openForm('updateOrder', scope.row.id)"
            v-hasPermi="['order:store-order:update']"
          >
            Sửa
          </el-button>
          <el-button
            v-if="isMemberOrder(scope.row) && scope.row.statusStr == '未发货'"
            link
            type="primary"
            @click="openForm('orderSend', scope.row.id)"
            v-hasPermi="['order:store-order:update']"
          >
            In phiếu
          </el-button>
          <el-button
            v-if="isMemberOrder(scope.row) && scope.row.statusStr == '退款中'"
            link
            type="primary"
            @click="openForm('refundOrder', scope.row.id)"
            v-hasPermi="['order:store-order:update']"
          >
            Xác nhận hoàn tiền
          </el-button>
          <el-dropdown>
            <el-button type="primary" link><Icon icon="ep:d-arrow-right" /> Thao tác</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-if="isMemberOrder(scope.row) && scope.row.statusStr == '未支付'" @click="handlePay(scope.row.id)">Xác nhận thanh toán</el-dropdown-item>
                <el-dropdown-item @click="openForm('orderDetail', scope.row.id)">Chi tiết đơn</el-dropdown-item>
                <el-dropdown-item @click="openForm('orderRecord', scope.row.id)">Lịch sử đơn</el-dropdown-item>
                <el-dropdown-item v-if="isMemberOrder(scope.row)" @click="handleDelete(scope.row.id)">Xóa đơn</el-dropdown-item>
                <el-dropdown-item v-if="isMemberOrder(scope.row) && scope.row.statusStr != '未支付'" @click="openForm('remark', scope.row.id)">Ghi chú đơn</el-dropdown-item>
                <el-dropdown-item v-if="isMemberOrder(scope.row) && scope.row.statusStr == '待收货'" @click="handleTake(scope.row.id)">Xác nhận đã nhận món</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          </div>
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
  <StoreOrderForm ref="formRef" @success="getList" />
  <OrderSend ref="formRef1" @success="getList" />
  <OrderSendInfo ref="formRef2" @success="getList" />
  <StoreOrderRemark ref="formRef3" @success="getList" />
  <OrderDetail ref="formRef4" />
  <OrderRecord ref="formRef5" />
  <StoreOrderRefund ref="formRef6" @success="getList" />
  </template>
  </section>
</template>

<script setup lang="ts" name="StoreOrder">
import { formatMoney } from '@/utils/formatMoney'
import { formatOrderStatus, formatPayType } from './presentation'
import { dateFormatter } from '@/utils/formatTime'
import download from '@/utils/download'
import * as StoreOrderApi from '@/api/mall/order/storeOrder'
import StoreOrderForm from './StoreOrderForm.vue'
import OrderSend from './OrderSend.vue'
import OrderSendInfo from './OrderSendInfo.vue'
import StoreOrderRemark from './StoreOrderRemark.vue'
import StoreOrderRefund from './StoreOrderRefund.vue'
import OrderDetail from './OrderDetail.vue'
import OrderRecord from './OrderRecord.vue'
import './guestDesk/desk.css'
import CounterSale from './counter/CounterSale.vue'
import { getCounterShops } from '@/api/mall/order/storeOrder/counter'
import { getVietQrStatus } from '@/api/mall/order/storeOrder/vietQrReview'
import type { GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import GuestDeskOrders from './GuestDeskOrders.vue'
import DeskTables from './tables/DeskTables.vue'
import GuestDeliveryOrders from './GuestDeliveryOrders.vue'
import GuestCashShift from './GuestCashShift.vue'
import CashShiftPanel from './shift/CashShiftPanel.vue'
import GuestVietQrReview from './GuestVietQrReview.vue'
import { checkPermi } from '@/utils/permission'
import type { TabsPaneContext } from 'element-plus'
const message = useMessage() // 消息弹窗
const { t } = useI18n() // 国际化

const loading = ref(true) // 列表的加载中
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  orderId: "",
  realName: "",
  userPhone: "",
  createTime: [],
  payTime: [],
  orderStatus: "",
  payStatus: "",
  orderType: ""

})
const queryFormRef = ref() // 搜索的表单
const exportLoading = ref(false) // 导出的加载中

const activeName = ref('guest-unpaid')
// Máy chủ quyết định chi nhánh nào được bán tại quầy. Chưa bật thì không hiện tab.
const counterShops = ref<GuestOrderShop[]>([])
if (checkPermi(['order:store-order:counter-create'])) {
  getCounterShops().then((shops) => (counterShops.value = shops)).catch(() => undefined)
}
// Bấm "Tạo đơn cho bàn này" trong sơ đồ bàn thì sang màn bán hàng với bàn đã chọn.
const counterTable = ref<{ shopId: number; tableId: number; label: string }>()
const sellAt = (table: { shopId: number; tableId: number; label: string }) => {
  counterTable.value = table
  activeName.value = 'guest-counter'
}
// Ba tab này theo trạng thái đơn của khách thành viên, luồng chưa mở bán.
const memberOrdersEnabled = import.meta.env.VITE_MEMBER_APP_ENABLED === 'true'
const canViewCashShift = computed(() => checkPermi(['order:store-order:guest-cash']))
const canViewDelivery = computed(() =>
  import.meta.env.VITE_GUEST_DELIVERY_ENABLED === 'true' && checkPermi(['order:store-order:query'])
)
// VietQR mô phỏng chỉ có ở bản demo.
const vietQrEnabled = import.meta.env.VITE_GUEST_VIETQR_ENABLED === 'true'
// payOS bật theo cấu hình máy chủ, không cần build lại Admin.
const payosEnabled = ref(false)
const pendingTransfers = ref(0)
const loadVietQrStatus = async () => {
  if (!checkPermi(['order:store-order:guest-cash'])) return
  const status = await getVietQrStatus().catch(() => undefined)
  if (!status) return
  payosEnabled.value = status.mode === 'payos'
  pendingTransfers.value = status.pending
}
void loadVietQrStatus()
// Tiền không khớp có thể tới bất cứ lúc nào, nên số trên tab phải tự cập nhật.
const vietQrTimer = window.setInterval(() => { if (!document.hidden && payosEnabled.value) void loadVietQrStatus() }, 60_000)
onUnmounted(() => window.clearInterval(vietQrTimer))
// Tắt payOS mà còn khoản treo thì vẫn phải có lối vào để xử lý.
const canViewVietQrReview = computed(() => (vietQrEnabled || payosEnabled.value || pendingTransfers.value > 0) && canViewCashShift.value)
const orderStatus = ref('')
const payStatus = ref('')

const handleClick = (tab: TabsPaneContext) => {
  if (String(tab.paneName ?? '').startsWith('guest-')) return
  queryParams.orderType = String(tab.paneName ?? '')
  handleQuery()
}

const queryOrderStatus = (value) => {
  queryParams.orderStatus = value
  handleQuery()
}
const queryPayStatus = (value) => {
  queryParams.payStatus = value
  handleQuery()
}

/** 查询列表 */
let latestRequest = 0
const getList = async () => {
  const request = ++latestRequest
  loading.value = true
  try {
    const data = await StoreOrderApi.getStoreOrderPage(queryParams)
    if (request !== latestRequest) return // bỏ kết quả của lần tìm cũ về trễ
    list.value = data.list
    // 发起导出
    total.value = data.total
  } finally {
    if (request === latestRequest) loading.value = false
  }
}



/** Đơn khách quét QR (uid 0) chỉ xử lý ở Quầy pha chế, máy chủ từ chối các thao tác này */
const isMemberOrder = (row) => Number(row.uid) !== 0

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
const formRef1 = ref()
const formRef2 = ref()
const formRef3 = ref()
const formRef4 = ref()
const formRef5 = ref()
const formRef6 = ref()
const openForm = (type: string, id?: number) => {
  if (type == 'updateOrder') {
    formRef.value.open(type, id)
  } else if (type == 'orderSend') {
    formRef1.value.open(type, id)
  }else if (type == 'sendInfo') {
    formRef2.value.open(type, id)
  }else if (type == 'remark') {
    formRef3.value.open(type, id)
  }else if (type == 'orderDetail') {
    formRef4.value.open(type, id)
  }else if (type == 'orderRecord') {
    formRef5.value.open(type, id)
  }else if (type == 'refundOrder') {
    formRef6.value.open(type, id)
  }

  
}

/** 删除按钮操作 */
const handleDelete = async (id: number) => {
  try {
    // 发起导出
    await message.delConfirm()
    // 发起导出
    await StoreOrderApi.deleteStoreOrder(id)
    message.success(t('common.delSuccess'))
    // 发起导出
    await getList()
  } catch {}
}

/** 确认付款按钮操作 */
const handlePay = async (id: number) => {
  try {
    // 发起导出
    await message.confirm('Xác nhận đơn này đã được thanh toán?')
    // 发起导出
    await StoreOrderApi.payStoreOrder(id)
    message.success(t('common.updateSuccess'))
    // 发起导出
    await getList()
  } catch {}
}

/** 确认收货按钮操作 */
const handleTake = async (id: number) => {
  try {
    // 发起导出
    await message.confirm('Xác nhận khách đã nhận món?')
    // 发起导出
    await StoreOrderApi.takeStoreOrder(id)
    message.success(t('common.updateSuccess'))
    // 发起导出
    await getList()
  } catch {}
}

/** 导出按钮操作 */
const handleExport = async () => {
  try {
    // 发起导出
    await message.exportConfirm()
    // 发起导出
    exportLoading.value = true
    const data = await StoreOrderApi.exportStoreOrder(queryParams)
    download.excel(data, 'don-hang.xlsx')
  } catch {
  } finally {
    exportLoading.value = false
  }
}

</script>

<style scoped  >
 img {
        height: 36px;
        display: block;
    }
.tabBox{
    width: 100%;
    height: 100%;
    display: flex;
    align-items: center
    }
.tabBox_img{
    width: 36px;
    height: 36px;
  }
.tabBox_img img{
  width: 100%;
  height: 100%;
}
.tabBox_tit{
    width :60%;
    font-size: 12px !important;
    margin: 0 2px 0 10px;
    letter-spacing: 1px;
    padding: 5px 0;
    box-sizing: border-box;
    text-align: left;
  }
  .tabBox_pice{
    width :30%;
    font-size: 12px !important;
    margin: 0 2px 0 10px;
    letter-spacing: 1px;
    padding: 5px 0;
    box-sizing: border-box;
    text-align: left;
  }

</style>
