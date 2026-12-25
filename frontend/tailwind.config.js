/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        void: '#09090F',
        surface: '#171323',
        'surface-elevated': '#1E192E',
        'purple-primary': '#9333EA',
        'purple-accent': '#C084FC',
        'text-primary': '#F8FAFC',
        'text-muted': '#A1A1AA',
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
        display: ['"Space Grotesk"', 'Inter', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'monospace'],
      },
      boxShadow: {
        'neon-sm': '0 0 18px rgba(147, 51, 234, 0.25)',
        'neon-md': '0 0 36px rgba(147, 51, 234, 0.35)',
        'neon-lg': '0 0 60px rgba(192, 132, 252, 0.28)',
      },
      backgroundImage: {
        'vidora-gradient': 'linear-gradient(135deg, #9333EA 0%, #C084FC 100%)',
        'vidora-radial': 'radial-gradient(ellipse at top, rgba(147, 51, 234, 0.18), transparent 65%)',
      },
    },
  },
  plugins: [],
};
