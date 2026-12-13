<script setup lang="ts">
withDefaults(
  defineProps<{
    compact?: boolean
    inverse?: boolean
  }>(),
  {
    compact: false,
    inverse: false,
  },
)
</script>

<template>
  <div
    class="brand-mark"
    :class="{ compact, inverse }"
    aria-label="FlowNex"
  >
    <div class="brand-symbol" aria-hidden="true">
      <span>F</span>
    </div>
    <div v-if="!compact" class="brand-copy">
      <strong>FlowNex</strong>
      <small>OPERATIONS</small>
    </div>
  </div>
</template>

<style scoped>
.brand-mark {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  color: #f3f7f4;
}

.brand-symbol {
  display: grid;
  width: 34px;
  height: 34px;
  place-items: center;
  border: 1px solid rgba(220, 239, 230, 0.45);
  border-radius: 6px;
  background: #dcefe6;
  color: #123a2b;
  font-size: 19px;
  font-weight: 760;
  line-height: 1;
}

.brand-copy {
  display: grid;
  gap: 1px;
}

.brand-copy strong {
  font-size: 17px;
  font-weight: 700;
  line-height: 1.15;
  letter-spacing: 0;
}

.brand-copy small {
  color: rgba(234, 243, 237, 0.56);
  font-size: 9px;
  font-weight: 650;
  line-height: 1.3;
  letter-spacing: 0.16em;
}

.brand-mark.inverse {
  color: #173b2d;
}

.brand-mark.inverse .brand-copy small {
  color: #738079;
}

.compact .brand-symbol {
  width: 32px;
  height: 32px;
}
</style>
