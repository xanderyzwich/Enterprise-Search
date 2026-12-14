// Small rules for the filter lists. Plain TypeScript, no Vue.

/** The list with the value added, or removed when it is already there. The list is not changed. */
export const toggled = (list: string[], value: string): string[] =>
  list.includes(value) ? list.filter(v => v !== value) : [...list, value]
