<script setup>
defineProps({ name: { type: String, required: true } })

const paths = {
  cup: 'M6 8h12l-1.5 12h-9L6 8ZM5 8h14M8 5h8M13 5l1-3M8 13h8',
  qr: 'M3 3h6v6H3zM15 3h6v6h-6zM3 15h6v6H3zM15 15h3v3h3m0-3v1m-6 5h1m4 0h1',
  bag: 'M5 8h14l1 13H4L5 8Zm4 2V6a3 3 0 0 1 6 0v4',
  info: 'M12 11v5m0-8h.01M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18Z',
  receipt: 'M6 3h12v18l-3-2-3 2-3-2-3 2V3Zm3 5h6m-6 4h6',
  arrow: 'm9 6 6 6-6 6',
  back: 'm15 6-6 6 6 6',
  plus: 'M12 5v14M5 12h14',
  minus: 'M5 12h14',
  close: 'm6 6 12 12M18 6 6 18',
  check: 'm5 12 5 5L19 8',
  wallet: 'M19 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0 0 4h13a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6m17 6h-5a1.5 1.5 0 0 0 0 3h5',
  refresh: 'M20 4v5h-5M4 20v-5h5m-4-5a7 7 0 0 1 12-5l3 4M4 15l3 4a7 7 0 0 0 12-5',
  trash: 'M5 6h14M9 6V3h6v3M7 6l1 14h8l1-14M10 10v6m4-6v6',
}
</script>

<template>
  <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor"
    stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
    <path :d="paths[name]" pathLength="1" />
  </svg>
</template>
