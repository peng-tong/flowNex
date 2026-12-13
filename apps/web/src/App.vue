<script setup lang="ts">
import zhCN from 'ant-design-vue/es/locale/zh_CN'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'

dayjs.locale('zh-cn')

const theme = {
  token: {
    colorPrimary: '#0f6b50',
    colorSuccess: '#237a57',
    colorWarning: '#ad6d16',
    colorError: '#b6403f',
    colorText: '#18231e',
    colorTextSecondary: '#68736d',
    colorBorder: '#dfe5e1',
    colorBgLayout: '#f4f6f5',
    borderRadius: 6,
    controlHeight: 36,
    fontFamily:
      '"Segoe UI", "PingFang SC", "Microsoft YaHei", system-ui, sans-serif',
  },
  components: {
    Button: {
      primaryShadow: 'none',
    },
    Table: {
      headerBg: '#f7f9f8',
      headerColor: '#5d6963',
      rowHoverBg: '#f7faf8',
    },
  },
}
</script>

<template>
  <a-config-provider :locale="zhCN" :theme="theme">
    <router-view />
  </a-config-provider>
</template>
