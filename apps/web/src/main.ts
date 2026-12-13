import { createApp } from 'vue'
import {
  Alert,
  Button,
  ConfigProvider,
  Drawer,
  Form,
  Input,
  InputNumber,
  Select,
  Table,
  Tabs,
  Tag,
  Textarea,
  Tooltip,
  Upload,
} from 'ant-design-vue'
import 'ant-design-vue/dist/reset.css'
import App from './App.vue'
import router from './router'
import { pinia } from './stores'
import './styles/base.css'

const app = createApp(App)

app.use(pinia)
app.use(router)
app.use(Alert)
app.use(Button)
app.use(ConfigProvider)
app.use(Drawer)
app.use(Form)
app.use(Input)
app.use(InputNumber)
app.use(Select)
app.use(Table)
app.use(Tabs)
app.use(Tag)
app.use(Tooltip)
app.use(Upload)
app.component('ATextarea', Textarea)
app.mount('#app')
