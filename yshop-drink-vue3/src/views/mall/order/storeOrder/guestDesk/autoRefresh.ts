import { computed, onActivated, onDeactivated, onMounted, onUnmounted, ref } from 'vue'
import { formatDate } from '@/utils/formatTime'

const REFRESH_MS = 10_000
const CHIME_KEY = 'shop-drink:new-order-chime'

/**
 * Tự tải lại danh sách ở quầy mỗi 10 giây khi nhân viên đang mở tab này.
 * `load` tải lại lặng lẽ (không che màn hình, không xóa danh sách đang xem) và báo lỗi khi tải hỏng.
 * `busy` trả về true để bỏ qua một nhịp: chưa chọn chi nhánh, đang mở hộp thoại, đang xử lý thao tác.
 * Màn hình gọi `synced()` sau mỗi lần tải xong, kể cả khi nhân viên tự bấm "Làm mới".
 */
export function useAutoRefresh(load: () => Promise<unknown>, busy: () => boolean) {
  const lost = ref(false)
  const syncedAt = ref('')
  const liveNote = computed(() =>
    lost.value
      ? 'Mất kết nối, đang thử lại…'
      : 'Tự cập nhật mỗi 10 giây' + (syncedAt.value ? ' · Lúc ' + syncedAt.value : '')
  )
  let timer: number | undefined
  let active = false
  let running = false

  const plan = () => {
    window.clearTimeout(timer)
    if (active) timer = window.setTimeout(poll, REFRESH_MS)
  }

  const poll = async () => {
    if (!active || running) return
    if (document.hidden || busy()) return plan()
    running = true
    try {
      await load()
      plan()
    } catch {
      lost.value = true
      plan()
    } finally {
      running = false
    }
  }

  const synced = () => {
    lost.value = false
    syncedAt.value = formatDate(new Date(), 'HH:mm:ss')
    if (!running) plan()
  }

  // Quay lại tab hoặc có mạng trở lại thì cập nhật ngay, không chờ hết nhịp.
  const wake = () => {
    if (!document.hidden) void poll()
  }

  const start = () => {
    if (active) return
    active = true
    document.addEventListener('visibilitychange', wake)
    window.addEventListener('online', wake)
    void poll()
  }

  const stop = () => {
    active = false
    window.clearTimeout(timer)
    document.removeEventListener('visibilitychange', wake)
    window.removeEventListener('online', wake)
  }

  onMounted(start)
  onActivated(start)
  onDeactivated(stop)
  onUnmounted(stop)

  return { lost, liveNote, synced }
}

// Cả trang dùng chung một AudioContext vì trình duyệt giới hạn số lượng.
let audio: AudioContext | undefined

const ring = (context: AudioContext) => {
  // Chưa được phát thì bỏ luôn, không để tiếng dồn lại rồi kêu chồng lên nhau.
  if (context.state !== 'running') return
  const start = context.currentTime + 0.03
  ;[784, 1046.5].forEach((pitch, index) => {
    const from = start + index * 0.18
    const tone = context.createOscillator()
    const level = context.createGain()
    tone.frequency.value = pitch
    level.gain.setValueAtTime(0.0001, from)
    level.gain.exponentialRampToValueAtTime(0.4, from + 0.02)
    level.gain.exponentialRampToValueAtTime(0.0001, from + 0.6)
    tone.connect(level).connect(context.destination)
    tone.start(from)
    tone.stop(from + 0.65)
  })
}

const savedChoice = () => {
  try {
    return localStorage.getItem(CHIME_KEY) !== 'off'
  } catch {
    return true
  }
}

/**
 * Chuông hai nốt báo đơn mới, tạo bằng Web Audio nên không cần tệp âm thanh.
 * Trình duyệt chỉ cho phát tiếng sau khi người dùng bấm hoặc gõ phím trên trang,
 * nên mỗi lần bấm hay gõ phím đều thử mở tiếng lại nếu đang bị chặn.
 */
export function useOrderChime() {
  const chimeOn = ref(savedChoice())
  const chimeBlocked = ref(false)
  let listening = false
  const ignore = () => undefined

  const unlock = async () => {
    audio ??= new AudioContext()
    if (audio.state !== 'running') await audio.resume()
    chimeBlocked.value = false
    return audio
  }

  const unlockOnGesture = () => {
    if (chimeOn.value && audio?.state !== 'running') unlock().catch(ignore)
  }

  const chime = () => {
    if (!chimeOn.value) return
    if (audio?.state === 'running') return ring(audio)
    chimeBlocked.value = true
    // Nếu trình duyệt mở tiếng ngay thì vẫn kịp báo. Mở trễ thì bỏ, tránh chuông kêu lạc lúc.
    const asked = Date.now()
    unlock().then((context) => {
      if (Date.now() - asked < 1500) ring(context)
    }, ignore)
  }

  /** Bật thì kêu thử một lần để nhân viên nghe được chuông. */
  const setChime = (value: boolean | string | number) => {
    chimeOn.value = value === true
    chimeBlocked.value = false
    try {
      localStorage.setItem(CHIME_KEY, chimeOn.value ? 'on' : 'off')
    } catch {
      // Không lưu được thì lần sau mở lại vẫn bật như mặc định.
    }
    if (chimeOn.value) unlock().then(ring, ignore)
  }

  const start = () => {
    if (listening) return
    listening = true
    document.addEventListener('click', unlockOnGesture, true)
    document.addEventListener('keydown', unlockOnGesture, true)
    if (!chimeOn.value) return
    // Trang vừa tải lại mà chưa ai bấm gì thì trình duyệt chưa cho phát tiếng.
    chimeBlocked.value = navigator.userActivation?.hasBeenActive === false
    unlock().catch(ignore)
  }

  const stop = () => {
    listening = false
    document.removeEventListener('click', unlockOnGesture, true)
    document.removeEventListener('keydown', unlockOnGesture, true)
  }

  onMounted(start)
  onActivated(start)
  onDeactivated(stop)
  onUnmounted(stop)

  return { chimeOn, chimeBlocked, setChime, chime }
}
