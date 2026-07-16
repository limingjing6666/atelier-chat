<script setup>
import { computed } from 'vue';

const props = defineProps({
  location: { type: String, required: true }, // e.g., '信阳 (河南, 中国)'
  condition: { type: String, required: true }, // e.g., '晴'
  temp: { type: String, required: true } // e.g., '28'
});

// 提取精简的地点名 (去除省份和国家，如把 "信阳 (河南, 中国)" 变成 "信阳")
const shortLocation = computed(() => {
  if (!props.location) return '未知地点';
  return props.location.split(' ')[0];
});

// 根据天气文本动态返回 SVG 路径和颜色
const weatherIcon = computed(() => {
  const text = props.condition || '';
  if (text.includes('晴')) {
    return {
      type: 'sun',
      color: '#ffcc00', // 太阳黄
      path: '<circle cx="12" cy="12" r="5"></circle><line x1="12" y1="1" x2="12" y2="3"></line><line x1="12" y1="21" x2="12" y2="23"></line><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line><line x1="1" y1="12" x2="3" y2="12"></line><line x1="21" y1="12" x2="23" y2="12"></line><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line>'
    };
  } else if (text.includes('雨')) {
    return {
      type: 'rain',
      color: '#0a84ff', // 苹果蓝
      path: '<path d="M20 16.2A4.5 4.5 0 0 0 17.5 8h-1.8A7 7 0 1 0 4 14.9"></path><path d="M16 14v6"></path><path d="M8 14v6"></path><path d="M12 16v6"></path>'
    };
  } else if (text.includes('雪')) {
    return {
      type: 'snow',
      color: '#64d2ff', // 浅蓝雪花
      path: '<path d="M20 16.2A4.5 4.5 0 0 0 17.5 8h-1.8A7 7 0 1 0 4 14.9"></path><path d="M8 15h.01"></path><path d="M8 19h.01"></path><path d="M12 17h.01"></path><path d="M12 21h.01"></path><path d="M16 15h.01"></path><path d="M16 19h.01"></path>'
    };
  } else if (text.includes('云') || text.includes('阴')) {
    return {
      type: 'cloud',
      color: '#a0a0a5', // 灰色云朵
      path: '<path d="M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z"></path>'
    };
  } else {
    // 默认展示多云转晴
    return {
      type: 'cloud-sun',
      color: '#f0f0f5', 
      path: '<path d="M12 2v2"></path><path d="m4.93 4.93 1.41 1.41"></path><path d="M2 12h2"></path><path d="m4.93 19.07 1.41-1.41"></path><path d="M20 12h2"></path><path d="m19.07 4.93-1.41 1.41"></path><path d="M15.94 13A5 5 0 0 0 6 15"></path><path d="M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z"></path>'
    };
  }
});
</script>

<template>
  <div class="weather-widget">
    <!-- 左侧：文本面板 -->
    <div class="text-panel">
      <div class="temp-text">{{ temp }}<span class="celsius">°</span></div>
      <div class="condition-text">{{ condition }}</div>
      <div class="location-text">{{ shortLocation }}</div>
    </div>

    <!-- 右侧：天气图标 -->
    <div class="icon-panel">
      <svg 
        xmlns="http://www.w3.org/2000/svg" 
        viewBox="0 0 24 24" 
        fill="none" 
        :stroke="weatherIcon.color" 
        stroke-width="2" 
        stroke-linecap="round" 
        stroke-linejoin="round" 
        class="weather-svg"
        v-html="weatherIcon.path"
      >
      </svg>
    </div>
  </div>
</template>

<style scoped>
.weather-widget {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: linear-gradient(145deg, #1f1f22, #18181a);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 18px;
  padding: 16px 24px;
  width: 320px;
  box-shadow: 0 10px 30px rgba(0, 0, 0, 0.3);
  margin-top: 12px;
  margin-bottom: 4px;
}

/* 文本面板 */
.text-panel {
  display: flex;
  flex-direction: column;
}

.temp-text {
  font-size: 42px;
  font-weight: 500;
  color: #ffffff;
  letter-spacing: -1px;
  line-height: 1;
  margin-bottom: 6px;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  display: flex;
  align-items: flex-start;
}

.celsius {
  font-size: 20px;
  margin-top: 4px;
  margin-left: 2px;
  color: rgba(255, 255, 255, 0.7);
}

.condition-text {
  font-size: 15px;
  font-weight: 500;
  color: #e0e0e5;
  margin-bottom: 2px;
}

.location-text {
  font-size: 13px;
  color: #8e8e93; /* 苹果次级灰色 */
}

/* 图标面板 */
.icon-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  /* 加一个微弱的发光效果 */
  filter: drop-shadow(0 0 12px rgba(255, 255, 255, 0.05));
}

.weather-svg {
  width: 100%;
  height: 100%;
}
</style>
