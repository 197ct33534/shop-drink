<template>
  <el-dropdown trigger="click" :disabled="printing" @command="print">
    <el-button :loading="printing" :link="link" :type="link ? 'primary' : undefined">In phiếu</el-button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item v-for="paper in papers" :key="paper" :command="paper">
          Giấy {{ paper }} mm{{ paper === lastPaper ? ' · dùng gần nhất' : '' }}
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { printOrderSlip } from '@/api/mall/order/storeOrder/cashShift'
import { renderOrderSlip } from './orderSlip.mjs'

type Paper = 58 | 80
const PAPER_KEY = 'shop-drink:slip-paper'

/** In phiếu tạm tính hoặc phiếu đã thu, tùy trạng thái của đơn trên máy chủ. In lỗi không ảnh hưởng đơn và khoản thu. */
const props = defineProps<{ orderId: number; shopId: number; link?: boolean }>()
const message = useMessage()
const printing = ref(false)
const lastPaper = ref(Number(localStorage.getItem(PAPER_KEY)) === 58 ? 58 : 80)
const papers = computed<Paper[]>(() => (lastPaper.value === 58 ? [58, 80] : [80, 58]))

const print = async (paper: Paper) => {
  if (printing.value) return
  // Mở cửa sổ ngay trong lượt bấm, nếu không trình duyệt sẽ chặn.
  const popup = window.open('', '_blank')
  if (!popup) {
    message.warning('Cho phép cửa sổ bật lên để in phiếu.')
    return
  }
  popup.opener = null
  printing.value = true
  localStorage.setItem(PAPER_KEY, String(paper))
  lastPaper.value = paper
  try {
    const slip = await printOrderSlip(props.orderId, props.shopId)
    const doc = popup.document
    doc.open()
    doc.write(renderOrderSlip(slip, paper))
    doc.close()
    await doc.fonts.ready
    // Giấy cuộn không có chiều dài cố định: đo nội dung rồi đặt trang vừa đủ để máy cắt đúng chỗ.
    const page = doc.createElement('style')
    const height = Math.ceil((doc.body.getBoundingClientRect().height * 25.4) / 96) + 2
    page.textContent = `@page { size: ${paper}mm ${Math.max(height, paper + 1)}mm; margin: 0 }`
    doc.head.append(page)
    popup.focus()
    popup.print()
  } catch {
    popup.close()
    message.warning('Chưa mở được bản in. Đơn và khoản thu không bị ảnh hưởng, bạn có thể in lại.')
  } finally {
    printing.value = false
  }
}
</script>
