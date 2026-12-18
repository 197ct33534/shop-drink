<script lang="ts" setup>
import { PropType } from 'vue'
import { propTypes } from '@/utils/propTypes'
import { useDesign } from '@/hooks/web/useDesign'

defineOptions({ name: 'ColorRadioPicker' })

const { getPrefixCls } = useDesign()

const prefixCls = getPrefixCls('color-radio-picker')

const props = defineProps({
  schema: {
    type: Array as PropType<string[]>,
    default: () => []
  },
  modelValue: propTypes.string.def('')
})

const emit = defineEmits(['update:modelValue', 'change'])

const colorVal = ref(props.modelValue)

watch(
  () => props.modelValue,
  (val: string) => {
    if (val === unref(colorVal)) return
    colorVal.value = val
  }
)

// 监听
watch(
  () => colorVal.value,
  (val: string) => {
    emit('update:modelValue', val)
    emit('change', val)
  }
)
</script>

<template>
  <div :class="prefixCls" class="flex flex-wrap gap-4px">
    <button
      v-for="item in schema"
      :key="item"
      type="button"
      :class="{ 'is-active': colorVal === item }"
      :aria-label="'Màu ' + item"
      :aria-pressed="colorVal === item"
      @click="colorVal = item"
    >
      <span class="swatch" :style="{ background: item }">
        <Icon v-if="colorVal === item" :size="13" icon="ep:check" />
      </span>
    </button>
  </div>
</template>

<style lang="scss" scoped>
$prefix-cls: #{$namespace}-color-radio-picker;

.#{$prefix-cls} {
  button {
    display: grid;
    width: 44px;
    height: 44px;
    place-items: center;
    padding: 0;
    border: 1px solid transparent;
    border-radius: var(--sd-r-pill);
    background: none;
    cursor: pointer;
  }

  .swatch {
    display: grid;
    width: 24px;
    height: 24px;
    place-items: center;
    border: 1px solid var(--sd-muted);
    border-radius: var(--sd-r-pill);
  }

  .is-active,
  button:focus-visible {
    border-color: var(--el-color-primary);
  }

  :deep(.el-icon) {
    border-radius: var(--sd-r-pill);
    background: var(--sd-surface);
    color: var(--sd-ink);
  }
}
</style>
