import { describe, expect, it } from 'vitest'
import { relaxationNotice } from '~/utils/relaxation'

describe('relaxationNotice', () => {
  it('says that a part may lack one word', () => {
    const text = relaxationNotice({ kind: 'ONE_WORD_MAY_MISS', searchedText: 'spark plug set' }, 'spark plug set')
    expect(text).toBe('No part has every word of "spark plug set". Showing parts that match most of them.')
  })

  it('names the word that was searched when only the product was', () => {
    const text = relaxationNotice({ kind: 'PRODUCT_WORD_ONLY', searchedText: 'gasket' }, 'oil pan gasket')
    expect(text).toBe('No part matches "oil pan gasket". Showing results for "gasket".')
  })
})
