<script setup>
import {
  ref,
  computed,
  watch,
  onMounted,
  onBeforeUnmount,
  nextTick,
  getCurrentInstance
} from 'vue';

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: 'Enter text' },
  buttonText: { type: String, default: 'Get Started' },
  type: { type: String, default: 'text' },
  name: { type: String, default: '' },
  ariaLabel: { type: String, default: '' },
  theme: { type: String, default: 'dark' },
  width: { type: [Number, String], default: '100%' },
  bend: { type: Number, default: 28 },
  height: { type: Number, default: 64 },
  cornerRadius: { type: Number, default: 18 },
  borderWidth: { type: Number, default: 1.5 },
  fontSize: { type: Number, default: 16 },
  backgroundColor: String,
  textColor: String,
  placeholderColor: String,
  borderColor: String,
  buttonColor: String,
  buttonTextColor: String,
  iconColor: String,
  shadowSize: { type: String, default: 'md' },
  shadowColor: String,
  showButton: { type: Boolean, default: true },
  showIcon: { type: Boolean, default: true },
});

const emit = defineEmits(['update:modelValue', 'submit']);

const uid = getCurrentInstance().uid;
const layoutPathId = `ci-text-${uid}`;
const buttonPathId = `ci-btn-${uid}`;
const clipId = `ci-clip-${uid}`;

const rootRef = ref(null);
const svgRef = ref(null);
const inputRef = ref(null);
const textRef = ref(null);
const btnMeasureRef = ref(null);
const scrollRef = ref(0);

const w = ref(0);
const caretIndex = ref(props.modelValue.length);
const focused = ref(false);
const caretU = ref(0);
const scrollLen = ref(0);
const btnTextW = ref(0);
const fontTick = ref(0);

const display = computed(() => {
  return props.type === 'password'
    ? '•'.repeat(props.modelValue.length)
    : props.modelValue;
});

const DEG = 180 / Math.PI;
const round2 = n => Math.round(n * 100) / 100;

const hexToRgba = (hex, alpha) => {
  if (!hex) return '';
  let h = String(hex).replace('#', '');
  if (h.length === 3) h = h.split('').map(c => c + c).join('');
  const n = parseInt(h.slice(0, 6), 16);
  if (Number.isNaN(n)) return hex;
  return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${alpha})`;
};

const SHADOWS = { sm: [5, 12, 0.3], md: [10, 24, 0.4], lg: [16, 40, 0.52] };

const THEMES = {
  dark: {
    backgroundColor: '#1B1722',
    textColor: '#f5f5f5',
    placeholderColor: '#a1a1aa',
    borderColor: '#392e4e',
    buttonColor: '#A855F7',
    buttonTextColor: '#ffffff',
    shadowColor: '#000000'
  },
  light: {
    backgroundColor: '#ffffff',
    textColor: '#1d2050',
    placeholderColor: '#9aa0b6',
    borderColor: '#262a56',
    buttonColor: '#4763eb',
    buttonTextColor: '#ffffff',
    shadowColor: '#0b0e2a'
  }
};

const palette = computed(() => THEMES[props.theme] || THEMES.dark);
const bgColor = computed(() => props.backgroundColor ?? palette.value.backgroundColor);
const fgColor = computed(() => props.textColor ?? palette.value.textColor);
const phColor = computed(() => props.placeholderColor ?? palette.value.placeholderColor);
const strokeColor = computed(() => props.borderColor ?? palette.value.borderColor);
const accentColor = computed(() => props.buttonColor ?? palette.value.buttonColor);
const btnFgColor = computed(() => props.buttonTextColor ?? palette.value.buttonTextColor);
const shColor = computed(() => props.shadowColor ?? palette.value.shadowColor);
const chipFill = computed(() => props.iconColor || accentColor.value);

let ro = null;

onMounted(() => {
  if (rootRef.value) {
    ro = new ResizeObserver(entries => {
      const cw = entries[0]?.contentRect?.width ?? rootRef.value.clientWidth;
      w.value = Math.round(cw);
    });
    ro.observe(rootRef.value);
  }

  if (document.fonts?.ready) {
    document.fonts.ready.then(() => {
      fontTick.value++;
    });
  }
});

onBeforeUnmount(() => {
  if (ro) ro.disconnect();
});

const buildGeometry = (width, bend, thickness, pad) => {
  const W = width;
  const T = thickness;
  const s = Math.max(-W * 0.35, Math.min(bend, W * 0.35));
  const a = Math.abs(s);
  const dir = s >= 0 ? 1 : -1;
  const svgH = T + a + pad * 2;

  if (a < 0.75) {
    const midY = pad + T / 2;
    return {
      straight: true,
      W,
      T,
      svgH,
      uPerLen: 1,
      point: (u, v) => [u, midY + v],
      angleAt: () => 0,
      uFromPoint: x => x
    };
  }

  const R = (W * W * 0.25 + a * a) / (2 * a);
  const cx = W / 2;
  const apexY = pad + T / 2 + (dir > 0 ? 0 : a);
  const cy = apexY + dir * R;
  const phi = Math.asin(Math.min(1, W / (2 * R)));

  return {
    straight: false,
    W,
    T,
    svgH,
    R,
    dir,
    uPerLen: W / (2 * R * phi),
    point: (u, v) => {
      const th = ((u - cx) / cx) * phi;
      const rho = R - dir * v;
      return [cx + rho * Math.sin(th), cy - dir * rho * Math.cos(th)];
    },
    angleAt: u => dir * ((u - cx) / cx) * phi * DEG,
    uFromPoint: (x, y) => {
      const th = Math.atan2(x - cx, dir * (cy - y));
      return cx + (th / phi) * cx;
    }
  };
};

const fmt = (g, u, v) => {
  const [x, y] = g.point(u, v);
  return `${round2(x)} ${round2(y)}`;
};

const edgeSeg = (g, uTo, v, ltr) => {
  if (g.straight) return `L ${fmt(g, uTo, v)}`;
  const rho = round2(g.R - g.dir * v);
  const sweep = ltr === (g.dir > 0) ? 1 : 0;
  return `A ${rho} ${rho} 0 0 ${sweep} ${fmt(g, uTo, v)}`;
};

const bentRectPathFunc = (g, u0, u1, vTop, vBot, radius) => {
  const rc = Math.max(0, Math.min(radius, (vBot - vTop) / 2, (u1 - u0) / 2));
  return [
    `M ${fmt(g, u0 + rc, vTop)}`,
    edgeSeg(g, u1 - rc, vTop, true),
    `Q ${fmt(g, u1, vTop)} ${fmt(g, u1, vTop + rc)}`,
    `L ${fmt(g, u1, vBot - rc)}`,
    `Q ${fmt(g, u1, vBot)} ${fmt(g, u1 - rc, vBot)}`,
    edgeSeg(g, u0 + rc, vBot, false),
    `Q ${fmt(g, u0, vBot)} ${fmt(g, u0, vBot - rc)}`,
    `L ${fmt(g, u0, vTop + rc)}`,
    `Q ${fmt(g, u0, vTop)} ${fmt(g, u0 + rc, vTop)}`,
    'Z'
  ].join(' ');
};

const bentLinePathFunc = (g, u0, u1, v) => `M ${fmt(g, u0, v)} ${edgeSeg(g, u1, v, true)}`;

const pad = computed(() => Math.ceil(props.borderWidth / 2) + 6);
const geom = computed(() => (w.value > 2 ? buildGeometry(w.value, props.bend, props.height, pad.value) : null));

const layoutInfo = computed(() => {
  if (!geom.value) return null;
  const T = props.height;
  const btnInset = Math.max(5, props.borderWidth + 4);
  const chipH = Math.min(34, Math.max(16, T * 0.34));
  const chipW = chipH * 1.25;
  const iconU = 22 + chipW / 2;
  const textStartU = props.showIcon ? 22 + chipW + 13 : 24;
  const btnW = props.showButton ? Math.max(btnTextW.value + props.fontSize * 2.7, T * 1.35) : 0;
  const btnU1 = geom.value.W - btnInset;
  const btnU0 = btnU1 - btnW;
  const textEndU = Math.max(textStartU + 20, props.showButton ? btnU0 - 14 : geom.value.W - 24);
  const winLen = (textEndU - textStartU) / geom.value.uPerLen;
  return { btnInset, chipH, chipW, iconU, textStartU, textEndU, btnU0, btnU1, winLen };
});

watch([display, caretIndex, w, fontTick], () => {
  nextTick(() => {
    if (btnMeasureRef.value) {
      const bw = btnMeasureRef.value.getComputedTextLength();
      if (Math.abs(btnTextW.value - bw) > 0.5) {
        btnTextW.value = bw;
      }
    }
    if (!geom.value || !layoutInfo.value) return;
    const textEl = textRef.value;
    const caret = Math.min(caretIndex.value, display.value.length);
    let caretLen = 0;
    let totalLen = 0;
    if (textEl && display.value.length) {
      try {
        totalLen = textEl.getSubStringLength(0, display.value.length);
        caretLen = caret > 0 ? textEl.getSubStringLength(0, caret) : 0;
      } catch {
        totalLen = 0;
        caretLen = 0;
      }
    }
    let next = scrollRef.value;
    if (caretLen - next > layoutInfo.value.winLen - 2) next = caretLen - layoutInfo.value.winLen + 2;
    if (caretLen - next < 0) next = caretLen;
    if (totalLen - next < layoutInfo.value.winLen) next = Math.max(0, totalLen - layoutInfo.value.winLen);
    next = Math.max(0, next);
    if (Math.abs(next - scrollRef.value) > 0.5) {
      scrollRef.value = next;
      scrollLen.value = next;
    }
    caretU.value = layoutInfo.value.textStartU + (caretLen - next) * geom.value.uPerLen;
  });
}, { immediate: true });

const handleInputChange = e => {
  emit('update:modelValue', e.target.value);
  caretIndex.value = e.target.selectionStart ?? e.target.value.length;
};

const handleSelect = e => {
  caretIndex.value = e.target.selectionStart ?? e.target.value.length;
};

const handleSubmit = e => {
  if (e?.preventDefault) e.preventDefault();
  emit('submit', props.modelValue);
};

const handleSurfaceClick = e => {
  const input = inputRef.value;
  if (!input) return;
  let idx = display.value.length;
  const svg = svgRef.value;
  const textEl = textRef.value;
  if (svg && geom.value && layoutInfo.value && textEl && display.value.length) {
    try {
      const pt = new DOMPoint(e.clientX, e.clientY).matrixTransform(svg.getScreenCTM().inverse());
      const target = scrollRef.value + (geom.value.uFromPoint(pt.x, pt.y) - layoutInfo.value.textStartU) / geom.value.uPerLen;
      let best = 0;
      let bestDist = Infinity;
      for (let i = 0; i <= display.value.length; i++) {
        const li = i === 0 ? 0 : textEl.getSubStringLength(0, i);
        const d = Math.abs(li - target);
        if (d < bestDist) {
          bestDist = d;
          best = i;
        }
      }
      idx = best;
    } catch {
      idx = display.value.length;
    }
  }
  input.focus();
  try {
    input.setSelectionRange(idx, idx);
  } catch {
    /* selection API unavailable for this input type */
  }
  caretIndex.value = idx;
};

const SELECTABLE_TYPES = ['text', 'search', 'tel', 'url', 'password'];
const safeType = computed(() => SELECTABLE_TYPES.includes(props.type) ? props.type : 'text');
const inputMode = computed(() => props.type === 'email' ? 'email' : props.type === 'number' ? 'decimal' : undefined);

const svgStyle = computed(() => {
  const shadow = SHADOWS[props.shadowSize];
  return shadow
    ? { filter: `drop-shadow(0 ${shadow[0]}px ${shadow[1]}px ${hexToRgba(shColor.value, shadow[2])})` }
    : {};
});

const bandPath = computed(() => {
  if (!geom.value || !layoutInfo.value) return '';
  return bentRectPathFunc(geom.value, 0, geom.value.W, -props.height / 2, props.height / 2, props.cornerRadius);
});
const layoutPath = computed(() => {
  if (!geom.value || !layoutInfo.value) return '';
  return bentLinePathFunc(geom.value, layoutInfo.value.textStartU - scrollLen.value * geom.value.uPerLen, geom.value.W, props.fontSize * 0.34);
});
const clipPath = computed(() => {
  if (!geom.value || !layoutInfo.value) return '';
  return bentRectPathFunc(geom.value, layoutInfo.value.textStartU - 6, layoutInfo.value.textEndU + 8, -props.height / 2, props.height / 2, 0);
});
const buttonPath = computed(() => {
  if (!geom.value || !layoutInfo.value || !props.showButton) return '';
  const btnH = props.height - layoutInfo.value.btnInset * 2;
  return bentRectPathFunc(geom.value, layoutInfo.value.btnU0, layoutInfo.value.btnU1, -props.height / 2 + layoutInfo.value.btnInset, props.height / 2 - layoutInfo.value.btnInset, Math.min(props.cornerRadius * 0.72, btnH / 2));
});
const buttonTextPath = computed(() => {
  if (!geom.value || !layoutInfo.value || !props.showButton) return '';
  return bentLinePathFunc(geom.value, layoutInfo.value.btnU0, layoutInfo.value.btnU1, props.fontSize * 0.34);
});

const getTransform = (u, v) => {
  if (!geom.value) return '';
  const [x, y] = geom.value.point(u, v);
  const angle = geom.value.angleAt(u);
  return `translate(${round2(x)} ${round2(y)}) rotate(${round2(angle)})`;
};
</script>

<template>
  <form
    ref="rootRef"
    class="curved-input"
    :class="{ 'curved-input--focused': focused }"
    :style="{ width: typeof width === 'number' ? `${width}px` : width }"
    @submit.prevent="handleSubmit"
    novalidate
  >
    <svg
      v-if="geom && layoutInfo"
      ref="svgRef"
      class="curved-input__svg"
      :width="geom.W"
      :height="round2(geom.svgH)"
      :viewBox="`0 0 ${geom.W} ${round2(geom.svgH)}`"
      :style="svgStyle"
      @pointerdown.prevent
      @click="handleSurfaceClick"
    >
      <defs>
        <clipPath :id="clipId">
          <path :d="clipPath" />
        </clipPath>
      </defs>

      <path class="curved-input__ring" :d="bandPath" fill="none" :stroke="accentColor" :stroke-width="borderWidth + 6" />
      <path :d="bandPath" :fill="bgColor" :stroke="strokeColor" :stroke-width="borderWidth" />

      <path :id="layoutPathId" :d="layoutPath" fill="none" />

      <g v-if="showIcon" :transform="getTransform(layoutInfo.iconU, 0)" aria-hidden="true">
        <slot name="icon">
          <rect :x="-layoutInfo.chipW / 2" :y="-layoutInfo.chipH / 2" :width="layoutInfo.chipW" :height="layoutInfo.chipH" :rx="layoutInfo.chipH * 0.27" :fill="chipFill" />
          <rect
            :x="-layoutInfo.chipW * 0.25"
            :y="-layoutInfo.chipH * 0.25"
            :width="layoutInfo.chipW * 0.5"
            :height="layoutInfo.chipH * 0.5"
            rx="1.4"
            fill="none"
            stroke="#ffffff"
            :stroke-width="Math.max(1.1, layoutInfo.chipH * 0.075)"
            stroke-linejoin="round"
          />
          <path
            :d="`M ${round2(-layoutInfo.chipW * 0.25)} ${round2(-layoutInfo.chipH * 0.25 + Math.max(1.1, layoutInfo.chipH * 0.075) * 0.4)} L 0 ${round2(layoutInfo.chipH * 0.5 * 0.14)} L ${round2(layoutInfo.chipW * 0.25)} ${round2(-layoutInfo.chipH * 0.25 + Math.max(1.1, layoutInfo.chipH * 0.075) * 0.4)}`"
            fill="none"
            stroke="#ffffff"
            :stroke-width="Math.max(1.1, layoutInfo.chipH * 0.075)"
            stroke-linejoin="round"
            stroke-linecap="round"
          />
        </slot>
      </g>

      <g :clip-path="`url(#${clipId})`">
        <text ref="textRef" :style="{ fontSize: `${fontSize}px`, fontWeight: 500 }" :fill="fgColor" xml:space="preserve" aria-hidden="true">
          <textPath :href="`#${layoutPathId}`">{{ display }}</textPath>
        </text>
        <text v-if="!display && placeholder" :style="{ fontSize: `${fontSize}px`, fontWeight: 500 }" :fill="phColor" xml:space="preserve" aria-hidden="true">
          <textPath :href="`#${layoutPathId}`">{{ placeholder }}</textPath>
        </text>
        <g
          v-if="focused"
          :transform="getTransform(caretU, 0)"
        >
          <line :y1="-Math.min(height * 0.58, fontSize * 1.45) / 2" :y2="Math.min(height * 0.58, fontSize * 1.45) / 2" :stroke="fgColor" stroke-width="1.5" stroke-linecap="round">
            <animate attributeName="opacity" values="1;0" dur="1.06s" calcMode="discrete" repeatCount="indefinite" />
          </line>
        </g>
      </g>

      <g
        v-if="showButton"
        class="curved-input__button"
        role="button"
        tabindex="0"
        :aria-label="buttonText"
        @click.stop="handleSubmit"
        @pointerdown.stop
        @keydown.enter.prevent="handleSubmit"
        @keydown.space.prevent="handleSubmit"
      >
        <path class="curved-input__button-bg" :d="buttonPath" :fill="accentColor" />
        <path :id="buttonPathId" :d="buttonTextPath" fill="none" />
        <text
          :fill="btnFgColor"
          text-anchor="middle"
          :style="{ fontSize: `${fontSize}px`, fontWeight: 600, pointerEvents: 'none' }"
        >
          <textPath :href="`#${buttonPathId}`" startOffset="50%">
            {{ buttonText }}
          </textPath>
        </text>
      </g>

      <text
        ref="btnMeasureRef"
        :style="{ fontSize: `${fontSize}px`, fontWeight: 600 }"
        x="-9999"
        y="-9999"
        visibility="hidden"
        aria-hidden="true"
      >
        {{ buttonText }}
      </text>
    </svg>

    <input
      ref="inputRef"
      class="curved-input__field"
      :type="safeType"
      :inputmode="inputMode"
      :name="name"
      :value="modelValue"
      @input="handleInputChange"
      @select="handleSelect"
      @keyup="handleSelect"
      @focus="focused = true"
      @blur="focused = false"
      :aria-label="ariaLabel || placeholder || 'Curved input'"
      autocomplete="off"
      autocapitalize="none"
      autocorrect="off"
      spellcheck="false"
    />
  </form>
</template>

<style scoped src="./CurvedInput.css"></style>
