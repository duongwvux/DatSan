import { activeFilterCount, parseVenueSearch, toSearchString } from '../search-params'

describe('bộ lọc tìm sân ↔ URL (Q21)', () => {
  it('đọc và ghi lại đủ tham số', () => {
    const search =
      'q=cau+long&sportId=s1&district=%C4%90%E1%BB%91ng+%C4%90a&minPrice=50000&maxPrice=200000&minRating=4&sort=minPricePerHour%2Casc&page=2'
    const params = parseVenueSearch(new URLSearchParams(search))
    expect(params).toMatchObject({
      q: 'cau long',
      sportId: 's1',
      district: 'Đống Đa',
      minPrice: 50000,
      maxPrice: 200000,
      minRating: 4,
      sort: 'minPricePerHour,asc',
      page: 2,
    })
    expect(parseVenueSearch(new URLSearchParams(toSearchString(params)))).toEqual(params)
  })

  it('bỏ qua giá trị rác và sắp xếp theo khoảng cách khi thiếu vị trí', () => {
    const params = parseVenueSearch(new URLSearchParams('minPrice=abc&sort=distance%2Casc&page=-3'))
    expect(params.minPrice).toBeUndefined()
    expect(params.sort).toBeUndefined()
    expect(params.page).toBe(0)
  })

  it('giữ sắp xếp khoảng cách khi có lat/lng', () => {
    const params = parseVenueSearch(new URLSearchParams('sort=distance%2Casc&lat=21.02&lng=105.8'))
    expect(params.sort).toBe('distance,asc')
  })

  it('không ghi trang 0 và giá trị rỗng lên URL', () => {
    expect(toSearchString({ page: 0, q: '' })).toBe('')
  })

  it('đếm số bộ lọc đang bật', () => {
    expect(activeFilterCount({ sportId: 'a', minRating: 4 })).toBe(2)
  })
})
