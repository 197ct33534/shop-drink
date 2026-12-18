<template>
  <main class="sign-in">
    <section class="sign-in__form" aria-label="Đăng nhập Shop Drink">
      <div class="sign-in__content">
        <div class="sign-in__brand">
          <CupMark />
          <span>Shop Drink</span>
        </div>
        <LoginForm />
      </div>
    </section>

    <section class="sign-in__hero" aria-labelledby="shop-drink-headline">
      <div class="sign-in__story">
        <h1 id="shop-drink-headline"
          >Quán đông vẫn<br class="sign-in__break" />
          không sót ly nào</h1
        >
        <p>Khách quét mã tại bàn, quầy nhận món ngay.</p>
        <LoginIllustration />
      </div>
    </section>
  </main>
</template>

<script lang="ts" setup>
import CupMark from '@/layout/components/Logo/src/CupMark.vue'
import { useAppStore } from '@/store/modules/app'
import LoginForm from './components/LoginForm.vue'
import LoginIllustration from './components/LoginIllustration.vue'

defineOptions({ name: 'Login' })

useAppStore().setIsDark(false)
</script>

<style scoped>
.sign-in {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  grid-template-areas: 'hero form';
  height: 100%;
  overflow: auto;
  color: var(--sd-ink);
  background: var(--sd-surface);
}

.sign-in__hero,
.sign-in__form {
  display: grid;
  place-items: center;
  padding: clamp(24px, 5.5vw, 84px);
}

.sign-in__form {
  grid-area: form;
}

.sign-in__content {
  width: min(100%, 392px);
}

.sign-in__brand {
  display: flex;
  align-items: center;
  gap: var(--sd-s3);
  margin-bottom: 56px;
  color: var(--sd-brand-strong);
  font-size: 24px;
  font-weight: var(--sd-fw-bold);
}

.sign-in__hero {
  grid-area: hero;
  background: var(--sd-brand);
  color: var(--sd-surface);
}

.sign-in__story {
  width: min(100%, 592px);
}

.sign-in__story h1 {
  margin: 0;
  font-size: clamp(40px, 4.6vw, 68px);
  font-weight: var(--sd-fw-bold);
  letter-spacing: -0.045em;
  line-height: 1.06;
}

.sign-in__story p {
  margin: var(--sd-s5) 0 var(--sd-s6);
  color: var(--sd-brand-soft);
  font-size: clamp(16px, 1.45vw, 20px);
  line-height: 1.5;
}

@media (max-width: 767px) {
  .sign-in {
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas: 'form' 'hero';
    grid-template-rows: auto 1fr;
  }

  .sign-in__hero,
  .sign-in__form {
    padding-block: var(--sd-s10);
  }

  .sign-in__brand {
    margin-bottom: var(--sd-s8);
  }

  .sign-in__story,
  .sign-in__content {
    width: min(100%, 480px);
  }

  .sign-in__story h1 {
    font-size: var(--sd-fs-h1);
  }

  .sign-in__break {
    display: none;
  }
}
</style>
