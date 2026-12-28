<template>
  <div class="guest-policy">
    <section class="policy-block">
      <h2>Người bán</h2>
      <dl>
        <div><dt>Tên</dt><dd>{{ policy.seller }}</dd></div>
        <div><dt>Địa chỉ</dt><dd>{{ policy.address }}</dd></div>
        <div v-if="policy.registrationNo"><dt>Mã số thuế hoặc số đăng ký</dt><dd>{{ policy.registrationNo }}</dd></div>
        <div><dt>Điện thoại</dt><dd><a :href="policy.phoneLink">{{ policy.phone }}</a></dd></div>
        <div v-if="policy.email"><dt>Email</dt><dd><a :href="'mailto:' + policy.email">{{ policy.email }}</a></dd></div>
        <div v-if="policy.platformNotice"><dt>Thông báo với cơ quan quản lý</dt><dd>{{ policy.platformNotice }}</dd></div>
      </dl>
    </section>
    <section v-for="section in policy.sections" :key="section.key" class="policy-block">
      <h2>{{ section.title }}</h2>
      <p>{{ section.body }}</p>
    </section>
    <p v-if="policy.publishedOn" class="policy-date">Áp dụng từ ngày {{ policy.publishedOn }}</p>
  </div>
</template>

<script setup>
/** Thông tin người bán và chính sách của quán. Nội dung là chữ thường do quán nhập, không phải HTML. */
defineProps({ policy: { type: Object, required: true } })
</script>

<style scoped>
.policy-block {
  padding: var(--sd-s4);
  margin-bottom: var(--sd-s3);
  border-radius: var(--sd-r-md);
  background: var(--sd-surface);
  box-shadow: var(--sd-shadow-1);
}
.policy-block h2 { margin: 0 0 var(--sd-s2); font-size: var(--sd-fs-h2); }
.policy-block p { margin: 0; white-space: pre-line; }
.policy-block dl { display: grid; gap: var(--sd-s2); margin: 0; }
.policy-block dt { color: var(--sd-ink-2); font-size: var(--sd-fs-small); }
.policy-block dd { margin: 0; }
.policy-block a { display: inline-block; padding: var(--sd-s2) 0; color: var(--sd-brand-strong); font-weight: var(--sd-fw-semi); }
.policy-date { margin: 0; color: var(--sd-ink-2); font-size: var(--sd-fs-small); }
</style>
