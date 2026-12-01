import { applicationSchema, toApplicationRequest, type ApplicationValues } from '../application-schema'

const valid: ApplicationValues = {
  dateOfBirth: '1990-05-01',
  nationalId: '001090000123',
  nationalIdIssueDate: '2021-06-01',
  permanentAddress: 'Đống Đa, Hà Nội',
  phone: '0912345678',
  bankName: 'Vietcombank',
  bankAccountNumber: '0011001234567',
  bankAccountHolder: 'NGUYEN VAN A',
  businessName: 'Hộ kinh doanh A',
  registeredAddress: 'Đống Đa, Hà Nội',
  businessSector: 'Kinh doanh sân thể thao',
  businessCapital: '500000000',
  employeeCount: '4',
  establishmentSubject: 'Cá nhân',
  proposedVenueName: 'Sân A',
  proposedVenueAddress: 'Đống Đa, Hà Nội',
  sportIds: ['s1'],
  proposedAreaM2: '900',
  proposedCourtCount: '3',
  openingHours: '06:00–22:00',
  facilityDescription: '',
  documents: {
    BUSINESS_REGISTRATION: 'f1',
    LAND_USE_OR_LEASE: 'f2',
    FIRE_SAFETY: 'f3',
    FACILITY_EQUIPMENT: 'f4',
  },
}

describe('applicationSchema (UC-04)', () => {
  it('chấp nhận hồ sơ đủ và chuyển sang OwnerApplicationRequest', () => {
    expect(applicationSchema.safeParse(valid).success).toBe(true)
    const request = toApplicationRequest(valid)
    expect(request.businessCapital).toBe(500_000_000)
    expect(request.proposedCourtCount).toBe(3)
    expect(request.documents).toHaveLength(4)
  })

  it('CCCD 12 số, phải chọn loại hình sân, đủ 4 giấy tờ', () => {
    const result = applicationSchema.safeParse({
      ...valid,
      nationalId: '123',
      sportIds: [],
      documents: { ...valid.documents, FIRE_SAFETY: '' },
    })
    const paths = result.error?.issues.map((issue) => issue.path.join('.'))
    expect(paths).toEqual(expect.arrayContaining(['nationalId', 'sportIds', 'documents.FIRE_SAFETY']))
  })

  it('số lượng sân phải là số nguyên dương', () => {
    expect(applicationSchema.safeParse({ ...valid, proposedCourtCount: '0' }).success).toBe(false)
    expect(applicationSchema.safeParse({ ...valid, proposedCourtCount: '2.5' }).success).toBe(false)
  })
})
