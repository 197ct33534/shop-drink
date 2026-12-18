<script lang="ts" setup>
import { useAppStore } from '@/store/modules/app'
import { propTypes } from '@/utils/propTypes'
import { useDesign } from '@/hooks/web/useDesign'

defineOptions({ name: 'Collapse' })

const { getPrefixCls } = useDesign()

const prefixCls = getPrefixCls('collapse')

defineProps({
  color: propTypes.string.def('')
})

const appStore = useAppStore()

const collapse = computed(() => appStore.getCollapse)

const toggleCollapse = () => {
  const collapsed = unref(collapse)
  appStore.setCollapse(!collapsed)
}
</script>

<template>
  <button
    :class="prefixCls"
    class="menu-toggle"
    type="button"
    :aria-label="collapse ? 'Mở menu' : 'Thu gọn menu'"
    :aria-expanded="!collapse"
    @click="toggleCollapse"
  >
    <Icon
      :color="color"
      :icon="collapse ? 'ep:expand' : 'ep:fold'"
      :size="18"
      class="cursor-pointer"
    />
  </button>
</template>

<style scoped>
.menu-toggle {
  display: grid;
  min-width: 44px;
  min-height: 44px;
  place-items: center;
  border: 0;
  border-radius: var(--sd-r-sm);
  background: var(--top-header-bg-color);
  cursor: pointer;
}
</style>
