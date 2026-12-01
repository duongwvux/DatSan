import { z } from 'zod'
import { dateOfBirthSchema, phoneSchema } from '@/entities/session'
import type { OwnerApplicationRequest, OwnerDocumentType } from '@/entities/owner-application'

const required = (label: string, max = 255) =>
  z
    .string()
    .trim()
    .min(1, `Vui lòng nhập ${label}`)
    .max(max, `${label[0]!.toUpperCase()}${label.slice(1)} quá dài`)

const positiveInt = (label: string) =>
  z
    .string()
    .trim()
    .min(1, `Vui lòng nhập ${label}`)
    .regex(/^\d+$/, `${label[0]!.toUpperCase()}${label.slice(1)} phải là số nguyên`)
    .refine((value) => Number(value) > 0, `${label[0]!.toUpperCase()}${label.slice(1)} phải lớn hơn 0`)

const DOCUMENT_TYPES: OwnerDocumentType[] = [
  'BUSINESS_REGISTRATION',
  'LAND_USE_OR_LEASE',
  'FIRE_SAFETY',
  'FACILITY_EQUIPMENT',
]

/** Hồ sơ chủ sân theo mo-ta-du-an.md và OwnerApplicationRequest (mục 7.2). Số lưu dạng chuỗi trong form. */
export const applicationSchema = z.object({
  // Bước 1: cá nhân + nhận tiền
  dateOfBirth: dateOfBirthSchema,
  nationalId: z
    .string()
    .trim()
    .regex(/^\d{12}$/, 'Số CCCD gồm 12 chữ số'),
  nationalIdIssueDate: z
    .string()
    .min(1, 'Vui lòng chọn ngày cấp')
    .refine((value) => new Date(value) <= new Date(), 'Ngày cấp không hợp lệ'),
  permanentAddress: required('địa chỉ thường trú'),
  phone: phoneSchema,
  bankName: required('tên ngân hàng', 100),
  bankAccountNumber: z
    .string()
    .trim()
    .regex(/^\d{6,20}$/, 'Số tài khoản gồm 6–20 chữ số'),
  bankAccountHolder: required('tên chủ tài khoản', 100),
  // Bước 2: hộ kinh doanh
  businessName: required('tên hộ kinh doanh'),
  registeredAddress: required('địa chỉ trụ sở'),
  businessSector: required('ngành nghề kinh doanh'),
  businessCapital: positiveInt('vốn kinh doanh'),
  employeeCount: positiveInt('số lao động'),
  establishmentSubject: required('chủ thể thành lập', 100),
  // Bước 3: cơ sở / sân
  proposedVenueName: required('tên cơ sở'),
  proposedVenueAddress: required('địa chỉ cơ sở'),
  sportIds: z.array(z.string()).min(1, 'Chọn ít nhất một loại hình sân'),
  proposedAreaM2: positiveInt('diện tích'),
  proposedCourtCount: positiveInt('số lượng sân'),
  openingHours: required('thời gian hoạt động', 200),
  facilityDescription: z.string().trim().max(2000, 'Mô tả tối đa 2000 ký tự'),
  // Bước 4: giấy tờ — mỗi loại một tệp
  documents: z.object(
    Object.fromEntries(
      DOCUMENT_TYPES.map((type) => [type, z.string().min(1, 'Vui lòng đính kèm giấy tờ này')]),
    ) as Record<OwnerDocumentType, z.ZodString>,
  ),
})

export type ApplicationValues = z.input<typeof applicationSchema>

export const STEPS: Array<{ title: string; fields: Array<keyof ApplicationValues> }> = [
  {
    title: 'Thông tin cá nhân',
    fields: [
      'dateOfBirth',
      'nationalId',
      'nationalIdIssueDate',
      'permanentAddress',
      'phone',
      'bankName',
      'bankAccountNumber',
      'bankAccountHolder',
    ],
  },
  {
    title: 'Hộ kinh doanh',
    fields: [
      'businessName',
      'registeredAddress',
      'businessSector',
      'businessCapital',
      'employeeCount',
      'establishmentSubject',
    ],
  },
  {
    title: 'Cơ sở và sân',
    fields: [
      'proposedVenueName',
      'proposedVenueAddress',
      'sportIds',
      'proposedAreaM2',
      'proposedCourtCount',
      'openingHours',
      'facilityDescription',
    ],
  },
  { title: 'Giấy tờ', fields: ['documents'] },
  { title: 'Xem lại', fields: [] },
]

export { DOCUMENT_TYPES }

export function toApplicationRequest(values: ApplicationValues): OwnerApplicationRequest {
  return {
    dateOfBirth: values.dateOfBirth,
    nationalId: values.nationalId.trim(),
    nationalIdIssueDate: values.nationalIdIssueDate,
    permanentAddress: values.permanentAddress.trim(),
    phone: values.phone.trim(),
    businessName: values.businessName.trim(),
    registeredAddress: values.registeredAddress.trim(),
    businessSector: values.businessSector.trim(),
    businessCapital: Number(values.businessCapital),
    employeeCount: Number(values.employeeCount),
    establishmentSubject: values.establishmentSubject.trim(),
    proposedVenueName: values.proposedVenueName.trim(),
    proposedVenueAddress: values.proposedVenueAddress.trim(),
    sportIds: values.sportIds,
    proposedAreaM2: Number(values.proposedAreaM2),
    proposedCourtCount: Number(values.proposedCourtCount),
    openingHours: values.openingHours.trim(),
    facilityDescription: values.facilityDescription.trim(),
    bankName: values.bankName.trim(),
    bankAccountNumber: values.bankAccountNumber.trim(),
    bankAccountHolder: values.bankAccountHolder.trim(),
    documents: DOCUMENT_TYPES.map((type) => ({ type, uploadId: values.documents[type] })),
  }
}
