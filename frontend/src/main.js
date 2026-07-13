import { createApp } from 'vue';
import { createPinia } from 'pinia';
import App from './App.vue';
import router from './router';

// Global styles
import './styles/tokens.css';
import './styles/main.css';
import 'highlight.js/styles/atom-one-dark.css'; // Add highlight.js dark theme

const app = createApp(App);
const pinia = createPinia();

app.use(pinia);
app.use(router);
app.mount('#app');