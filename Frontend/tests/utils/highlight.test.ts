import { describe, expect, it } from 'vitest'
import { parseHighlight } from '~/utils/highlight'

const plain = (text: string) => ({ text, marked: false })
const marked = (text: string) => ({ text, marked: true })

describe('parseHighlight', () => {
  it('gives no parts for an empty string', () => {
    expect(parseHighlight('')).toEqual([])
  })

  it('gives one unmarked part for text without marks', () => {
    expect(parseHighlight('Brake Pads')).toEqual([plain('Brake Pads')])
  })

  it('separates marked words from the text around them', () => {
    expect(parseHighlight('Front <mark>Brake</mark> <mark>Pads</mark> Set')).toEqual([
      plain('Front '), marked('Brake'), plain(' '), marked('Pads'), plain(' Set'),
    ])
  })

  it('reads the tags in any letter case', () => {
    expect(parseHighlight('a <MARK>b</Mark> c')).toEqual([plain('a '), marked('b'), plain(' c')])
  })

  it('decodes the references the API sends', () => {
    expect(parseHighlight('Nut &amp; Bolt &lt;M8&gt; &quot;set&quot; it&#x27;s 1&#x2F;2 in &#39;x&#39; &#47;'))
      .toEqual([plain('Nut & Bolt <M8> "set" it\'s 1/2 in \'x\' /')])
  })

  it('decodes the text inside a mark too', () => {
    expect(parseHighlight('<mark>A &amp; B</mark>')).toEqual([marked('A & B')])
  })

  it('decodes only once: an escaped reference stays a reference', () => {
    expect(parseHighlight('&amp;lt;b&amp;gt;')).toEqual([plain('&lt;b&gt;')])
  })

  it('keeps a reference it does not know, and a number that is not a character', () => {
    expect(parseHighlight('&nbsp; &#0; &#x110000; &#xZZ;')).toEqual([plain('&nbsp; &#0; &#x110000; &#xZZ;')])
  })

  it('does not read any other tag: it stays text', () => {
    expect(parseHighlight('<img src=x onerror=alert(1)> and <script>x</script>'))
      .toEqual([plain('<img src=x onerror=alert(1)> and <script>x</script>')])
  })

  it('does not let a tag inside a mark become anything but text', () => {
    expect(parseHighlight('<mark><b>x</b></mark>')).toEqual([marked('<b>x</b>')])
  })

  it('keeps a mark that is not closed marked until the end', () => {
    expect(parseHighlight('a <mark>b')).toEqual([plain('a '), marked('b')])
  })

  it('ignores a closing tag with no opening tag', () => {
    expect(parseHighlight('a</mark>b')).toEqual([plain('a'), plain('b')])
  })

  it('does not read a mark tag that has attributes', () => {
    expect(parseHighlight('<mark onclick=x>b</mark>')).toEqual([plain('<mark onclick=x>b')])
  })
})
