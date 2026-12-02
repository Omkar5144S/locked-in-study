/**
 * Lucide Monochrome SVG Icon Helper (16px-18px, 1.75px stroke, currentColor)
 * References inline <svg id="lucide-sprite"> symbols injected in index.html.
 */
export function iconSvg(name, extraClass = '') {
  const cls = extraClass ? `li-icon ${extraClass}` : 'li-icon';
  return `<svg class="${cls}" aria-hidden="true"><use href="#icon-${name}"/></svg>`;
}

if (typeof window !== 'undefined') {
  window.iconSvg = iconSvg;
}
