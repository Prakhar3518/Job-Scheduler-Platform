/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        // Design tokens — see Phase 11 design plan. Charcoal-navy, not pure
        // black; amber as the single "active" accent; slate-blue reserved
        // for interactive/link elements so it never competes with amber's
        // "something is running" signal.
        bg: { DEFAULT: '#0B0E14', surface: '#131720', raised: '#1A202C' },
        border: { DEFAULT: '#232838' },
        ink: { DEFAULT: '#E4E7EC', muted: '#8B93A7', faint: '#5A6272' },
        accent: { DEFAULT: '#F5A623', dim: '#B87F1C' },
        link: { DEFAULT: '#5B7CFA', hover: '#7B96FF' },
        status: {
          queued: '#8B93A7',
          scheduled: '#5B7CFA',
          claimed: '#B87F1C',
          running: '#F5A623',
          completed: '#34D399',
          failed: '#F87171',
          retry: '#FB923C',
          deadletter: '#DC2626',
          cancelled: '#5A6272',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
      },
    },
  },
  plugins: [],
};
