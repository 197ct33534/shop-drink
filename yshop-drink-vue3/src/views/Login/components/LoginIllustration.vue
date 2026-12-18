<script setup lang="ts">
import { drinkVisual } from '@/utils/drinkVisual'

const cups = [
  { name: 'Trà đào cam sả', position: 'translate(5 112) rotate(-10 68 86) scale(2.14)' },
  { name: 'Trà sữa Hồng Trà', position: 'translate(329 112) rotate(12 72 92) scale(2.25)' },
  { name: 'Matcha latte', position: 'translate(252 172) rotate(-6 63 78) scale(1.96)' }
].map((cup) => ({ ...cup, ...drinkVisual(cup.name) }))
</script>

<template>
  <svg class="login-illustration" viewBox="0 0 480 345" aria-hidden="true" focusable="false">
    <ellipse cx="243" cy="181" rx="195" ry="129" fill="var(--sd-brand-strong)" />
    <ellipse
      cx="243"
      cy="181"
      rx="205"
      ry="137"
      fill="none"
      stroke="var(--sd-brand-soft)"
      stroke-opacity=".32"
    />
    <ellipse cx="241" cy="316" rx="195" ry="12" fill="var(--sd-brand-strong)" opacity=".64" />
    <g fill="none" stroke="var(--sd-brand-soft)" stroke-linecap="round" stroke-width="2">
      <path d="M72 76v20m-10-10h20M410 63v28m-14-14h28M449 171v14m-7-7h14" />
      <circle cx="94" cy="115" r="3" />
      <circle cx="379" cy="105" r="3" />
    </g>
    <g transform="translate(143 18) rotate(-9 79 139)">
      <rect x="4" y="6" width="155" height="286" rx="28" fill="var(--sd-ink)" opacity=".2" />
      <rect width="155" height="286" rx="28" fill="var(--sd-ink)" />
      <rect x="6" y="6" width="143" height="274" rx="23" fill="var(--sd-surface)" />
      <rect x="15" y="17" width="125" height="72" rx="14" fill="var(--sd-brand-soft)" />
      <rect x="56" y="12" width="43" height="7" rx="3.5" fill="var(--sd-ink)" />
      <rect x="57" y="32" width="41" height="29" rx="8" fill="var(--sd-brand)" />
      <path
        d="M71 42h13l-2 11h-9zm9-5-2 5"
        fill="none"
        stroke="var(--sd-surface)"
        stroke-linecap="round"
        stroke-linejoin="round"
        stroke-width="2"
      />
      <rect x="47" y="70" width="61" height="5" rx="2.5" fill="var(--sd-brand)" opacity=".58" />
      <rect x="26" y="101" width="103" height="103" rx="12" fill="var(--sd-bg)" />
      <g transform="translate(44 119)" fill="var(--sd-ink)">
        <path
          d="M0 0h21v21H0zm4 4v13h13V4zm4 4h5v5H8zM46 0h21v21H46zm4 4v13h13V4zm4 4h5v5h-5zM0 46h21v21H0zm4 4v13h13V50zm4 4h5v5H8z"
          fill-rule="evenodd"
        />
        <path
          d="M27 0h6v12h-6zm9 6h5v18h-5zm-10 13h7v7h-7zM1 27h7v13H1zm11 1h14v6H12zm12 10h9v13h-6V44h-3zm18-11h17v7H42zm20-3h5v20h-5zm-26 7h6v12h-6zm11 8h11v8H47zm-8 10h7v18h-7zm-13 7h8v11h-8zm25-5h7v8h-7zm7 8h9v8h-9zm4-11h5v7h-5zm-12 14h5v5h-5z"
        />
      </g>
      <rect x="39" y="219" width="77" height="5" rx="2.5" fill="var(--sd-line)" />
      <rect x="25" y="236" width="105" height="16" rx="8" fill="var(--sd-brand)" />
      <rect x="58" y="269" width="39" height="3" rx="1.5" fill="var(--sd-ink)" opacity=".28" />
    </g>
    <g v-for="cup in cups" :key="cup.name" :transform="cup.position">
      <rect
        x="35"
        y="1"
        width="5"
        height="24"
        rx="2.5"
        fill="var(--sd-brand-soft)"
        transform="rotate(14 37.5 13)"
      />
      <path
        d="M11 22 Q32 9 53 22 Z"
        fill="var(--sd-surface)"
        stroke="var(--sd-ink)"
        stroke-opacity=".08"
      />
      <rect
        x="8"
        y="20"
        width="48"
        height="7"
        rx="3.5"
        fill="var(--sd-surface)"
        stroke="var(--sd-ink)"
        stroke-opacity=".1"
      />
      <path
        d="M11 27 L53 27 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z"
        fill="var(--sd-surface)"
        fill-opacity=".8"
      />
      <path d="M12 35 L52 35 L48 74 Q47.4 78 43 78 L21 78 Q16.6 78 16 74 Z" :fill="cup.tint" />
      <path d="M13 46 L51 46 L49.7 58 L14.3 58 Z" fill="var(--sd-brand)" />
      <path d="M27 52 q5 -6 10 0 q-5 6 -10 0 Z" fill="var(--sd-surface)" fill-opacity=".9" />
      <g v-if="cup.pearls" fill="var(--sd-ink)">
        <circle cx="22" cy="72" r="2.6" />
        <circle cx="28" cy="74" r="2.6" />
        <circle cx="34" cy="72.5" r="2.6" />
        <circle cx="40" cy="74" r="2.6" />
        <circle cx="25" cy="67.5" r="2.6" />
        <circle cx="37" cy="68" r="2.6" />
      </g>
      <path
        d="M17.5 31 L20.5 72"
        stroke="var(--sd-surface)"
        stroke-opacity=".55"
        stroke-width="3"
        stroke-linecap="round"
      />
    </g>
  </svg>
</template>

<style scoped>
.login-illustration {
  display: block;
  width: 100%;
  max-height: 448px;
}
</style>
