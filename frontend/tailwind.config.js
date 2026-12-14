export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  darkMode: 'class',
  safelist: ['btn-primary', 'btn-secondary', 'btn-danger'], // built dynamically in Button
  theme: {
    extend: {
      colors: { navy: { 50: '#eef3fb', 100: '#d9e4f5', 500: '#2f5da8', 600: '#234a8c', 700: '#1a3a70', 800: '#122b55', 900: '#0b1d3c', 950: '#061126' } },
      fontFamily: { sans: ['Inter', 'system-ui', 'Segoe UI', 'sans-serif'] },
    },
  },
};
