import { defineStore } from 'pinia'
import { store } from '../index'
import vi from 'element-plus/es/locale/lang/vi'
import { CACHE_KEY, useCache } from '@/hooks/web/useCache'
import { LocaleDropdownType } from '@/types/localeDropdown'

const { wsCache } = useCache()

// Bản dành cho thị trường Việt Nam chỉ có tiếng Việt
const DEFAULT_LANG: LocaleType = 'vi'
const elLocaleMap: Partial<Record<LocaleType, typeof vi>> = {
  vi
}
interface LocaleState {
  currentLocale: LocaleDropdownType
  localeMap: LocaleDropdownType[]
}

export const useLocaleStore = defineStore('locales', {
  state: (): LocaleState => {
    return {
      // Không đọc ngôn ngữ đã lưu: trình duyệt từng chọn 'zh-CN' hoặc 'en' cũng về tiếng Việt
      currentLocale: {
        lang: DEFAULT_LANG,
        elLocale: elLocaleMap[DEFAULT_LANG]
      },
      // 多语言
      localeMap: [
        {
          lang: DEFAULT_LANG,
          name: 'Tiếng Việt'
        }
      ]
    }
  },
  getters: {
    getCurrentLocale(): LocaleDropdownType {
      return this.currentLocale
    },
    getLocaleMap(): LocaleDropdownType[] {
      return this.localeMap
    }
  },
  actions: {
    setCurrentLocale(localeMap: LocaleDropdownType) {
      // this.locale = Object.assign(this.locale, localeMap)
      const lang = elLocaleMap[localeMap?.lang] ? localeMap.lang : DEFAULT_LANG
      this.currentLocale.lang = lang
      this.currentLocale.elLocale = elLocaleMap[lang]
      wsCache.set(CACHE_KEY.LANG, lang)
    }
  }
})

export const useLocaleStoreWithOut = () => {
  return useLocaleStore(store)
}
