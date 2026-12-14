// The API marks the matched words of a name or a snippet with <mark>...</mark>, and its text is HTML
// escaped. This turns that string into plain text parts, so a component can show it without
// v-html: the browser never reads the text as HTML. Plain TypeScript, no Vue.

export interface HighlightPart {
  text: string
  marked: boolean
}

const NAMED: Record<string, string> = { amp: '&', lt: '<', gt: '>', quot: '"', apos: '\'' }

/** The text with the HTML character references decoded, in one pass: `&amp;lt;` becomes `&lt;`. */
function decode(text: string): string {
  return text.replace(/&(?:#x([0-9a-f]+)|#(\d+)|(amp|lt|gt|quot|apos));/gi, (reference, hex?: string, dec?: string, name?: string) => {
    if (name) return NAMED[name.toLowerCase()] ?? reference
    const code = hex ? Number.parseInt(hex, 16) : Number.parseInt(dec ?? '', 10)
    return Number.isInteger(code) && code > 0 && code <= 0x10FFFF ? String.fromCodePoint(code) : reference
  })
}

/**
 * The parts of a highlighted string: the text, and whether it is marked. Only `<mark>` and `</mark>`
 * are read as tags. Any other `<` is part of the text, because the API escapes the text it sends.
 */
export function parseHighlight(highlighted: string): HighlightPart[] {
  const parts: HighlightPart[] = []
  let marked = false
  for (const piece of highlighted.split(/(<\/?mark>)/i)) {
    if (/^<mark>$/i.test(piece)) marked = true
    else if (/^<\/mark>$/i.test(piece)) marked = false
    else if (piece) parts.push({ text: decode(piece), marked })
  }
  return parts
}
