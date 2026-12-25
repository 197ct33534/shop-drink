<template>
 <el-drawer v-model="drawer" :title="dialogTitle" size="50%">
    <div>
      <el-tabs v-model="activeName" class="demo-tabs" @tab-click="handleClick">
        <el-tab-pane label="Thông tin thành viên" name="first">
           <el-descriptions title="Thông tin cơ bản" :column="2">
            <el-descriptions-item label="Ảnh đại diện"><el-image style="width: 50px; height: 50px" :src="DetailData.avatar" /></el-descriptions-item>
            <el-descriptions-item label="Biệt danh">{{ DetailData.nickname }}</el-descriptions-item>
            <el-descriptions-item label="Số dư">{{ formatMoney(DetailData.nowMoney, 'VND') }}</el-descriptions-item>
            <el-descriptions-item label="Ngày sinh">{{ DetailData.birthday }}</el-descriptions-item>
            <el-descriptions-item label="Số điện thoại">{{ DetailData.mobile }}</el-descriptions-item>
            <el-descriptions-item label="Số giấy tờ tùy thân">{{ DetailData.cardId }}</el-descriptions-item>
          </el-descriptions>
          <el-descriptions title="Tổng quan thành viên" :column="2">
            <el-descriptions-item label="Thẻ thành viên">{{ DetailData.cardName ? DetailData.cardName : 'Không có' }}</el-descriptions-item>
            <el-descriptions-item label="Điểm tích lũy">{{ DetailData.integral }}</el-descriptions-item>
            <el-descriptions-item label="Hoa hồng">{{ formatMoney(DetailData.brokeragePrice, 'VND') }}</el-descriptions-item>
            <el-descriptions-item label="Số ngày điểm danh liên tiếp">{{ DetailData.signNum }}</el-descriptions-item>
            <el-descriptions-item label="IP đăng nhập">{{ DetailData.loginIp }}</el-descriptions-item>
            <el-descriptions-item label="Hạng">{{ DetailData.level }}</el-descriptions-item>
            <el-descriptions-item label="ID người giới thiệu">{{ DetailData.spreadUid }}</el-descriptions-item>
            <el-descriptions-item label="Số lần mua">{{ DetailData.payCount }}</el-descriptions-item>
            <el-descriptions-item label="Số người được giới thiệu">{{ DetailData.spreadCount }}</el-descriptions-item>
            <el-descriptions-item label="Kênh đăng nhập">
              <span v-if="DetailData.loginType == 'h5'">Thực đơn QR</span>
              <span v-else>Khác</span>
            </el-descriptions-item>
            <el-descriptions-item label="Ngày đăng ký">{{ formatDate(DetailData.createTime, 'DD/MM/YYYY HH:mm:ss') }}</el-descriptions-item>
          </el-descriptions>
        </el-tab-pane>
        <el-tab-pane label="Lịch sử giao dịch" name="second">
             <el-table v-loading="loading" :data="list">
              <el-table-column label="Thu/chi" align="center" prop="pm">
                  <template #default="scope">
                    <span v-if="scope.row.pm == 0">Chi</span>
                    <span v-else-if="scope.row.pm == 1">Thu</span>
                    <span v-else>Không rõ</span>
                  </template>
              </el-table-column>
              <el-table-column label="Tiêu đề giao dịch" align="center" prop="title" />
              <el-table-column label="Nhóm giao dịch" align="center" prop="category">
                 <template #default="scope">
                    <span v-if="scope.row.category == 'now_money'">Số dư</span>
                    <span v-else-if="scope.row.category == 'integral'">Điểm tích lũy</span>
                    <span v-else>Không rõ</span>
                  </template>
              </el-table-column>
              <el-table-column label="Loại giao dịch" align="center" prop="type">
                <template #default="scope">
                    <span v-if="scope.row.type == 'recharge'">Nạp tiền</span>
                    <span v-else-if="scope.row.type == 'brokerage'">Trả hoa hồng</span>
                    <span v-else-if="scope.row.type == 'pay_product'">Chi tiêu</span>
                    <span v-else-if="scope.row.type == 'extract'">Rút tiền</span>
                    <span v-else-if="scope.row.type == 'pay_product_refund'">Hoàn tiền</span>
                    <span v-else-if="scope.row.type == 'system_add'">Hệ thống cộng</span>
                    <span v-else-if="scope.row.type == 'system_sub'">Hệ thống trừ</span>
                    <span v-else-if="scope.row.type == 'deduction'">Khấu trừ</span>
                    <span v-else-if="scope.row.type == 'gain'">Thưởng</span>
                    <span v-else-if="scope.row.type == 'sign'">Điểm danh</span>
                    <span v-else-if="scope.row.type == 'vip_card'">Thẻ thành viên</span>
                    <span v-else>Không rõ</span>
                  </template>
              </el-table-column>
              <el-table-column label="Số tiền" align="center" prop="number">
                    <template #default="scope">
                      <span v-if="scope.row.pm == 1">+</span>
                      <span v-else>-</span>
                      <span>{{ formatBillValue(scope.row, scope.row.number) }}</span>
                    </template>
              </el-table-column>
              <el-table-column label="Số dư còn lại" align="center" prop="balance">
                    <template #default="scope">{{ formatBillValue(scope.row, scope.row.balance) }}</template>
              </el-table-column>
              <el-table-column label="Ghi chú" align="center" prop="mark" width="200" />
              <el-table-column
                label="Ngày tạo"
                align="center"
                prop="createTime"
                :formatter="dateFormatter"
                width="100"
              />
            </el-table>
            <!-- 分页 -->
            <Pagination
              :total="total"
              v-model:page="queryParams.pageNo"
              v-model:limit="queryParams.pageSize"
              @pagination="getList"
            />
        </el-tab-pane>
      </el-tabs>
     
    </div>
  </el-drawer>
</template>
<script setup lang="ts">
import * as UserApi from '@/api/member/user'
import { formatDate } from '@/utils/formatTime'
import type { TabsPaneContext } from 'element-plus'
import * as UserBillApi from '@/api/member/userBill'
import { dateFormatter } from '@/utils/formatTime'
import { formatMoney } from '@/utils/formatMoney'

// Sổ giao dịch ghi cả tiền (now_money) lẫn điểm tích lũy (integral)
const formatBillValue = (row: any, value: any) =>
  row.category == 'integral' ? `${Number(value ?? 0)} điểm` : formatMoney(value, 'VND')

const { t } = useI18n() // 国际化
// const message = useMessage() // 消息弹窗
const dialogTitle = ref('') // 弹窗的标题
const drawer = ref(false)
const DetailData = ref({})
const activeName = ref('first')
const loading = ref(false)
const total = ref(0) // 列表的总页数
const list = ref([]) // 列表的数据
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  uid: null,
  linkId: null,
  pm: null,
  title: null,
  category: null,
  type: null,
  number: null,
  balance: null,
  mark: null,
  createTime: [],
  status: null
})
/** 打开弹窗 */
const open = async (type: string, id?: number) => {
  drawer.value = true
  dialogTitle.value = t('action.' + type)
  DetailData.value = await UserApi.getUser(id)
  queryParams.uid = id
  getList()
}
defineExpose({ open }) // 提供 open 方法，用于打开弹窗

const handleClick = (tab: TabsPaneContext, event: Event) => {
}
/** 查询列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await UserBillApi.getUserBillPage(queryParams)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}
</script>
<style scoped>
</style>
