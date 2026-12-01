import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery } from '@tanstack/react-query'
import { Check, ChevronLeft, ChevronRight, Loader2 } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useForm } from 'react-hook-form'
import {
  OWNER_DOCUMENT_LABEL,
  ownerApplicationApi,
  type OwnerApplication,
} from '@/entities/owner-application'
import { sportQueries } from '@/entities/sport'
import type { CurrentUser } from '@/entities/session'
import { ApiError, errorMessage, type UploadedFile } from '@/shared/api'
import { cn, formatDate, formatVnd } from '@/shared/lib'
import { Button, DetailList, FileUpload, FormAlert, FormField, Input, Textarea } from '@/shared/ui'
import {
  DOCUMENT_TYPES,
  STEPS,
  applicationSchema,
  toApplicationRequest,
  type ApplicationValues,
} from '../model/application-schema'

/** UC-04 — nộp hồ sơ chủ sân nhiều bước → xem lại → gửi (POST /owner-applications). */
export function OwnerApplicationForm({
  user,
  onSubmitted,
}: {
  user: CurrentUser
  onSubmitted: (application: OwnerApplication) => void
}) {
  const [step, setStep] = useState(0)
  const [files, setFiles] = useState<Partial<Record<string, UploadedFile>>>({})
  const { data: sports } = useQuery(sportQueries.list())
  const form = useForm<ApplicationValues>({
    resolver: zodResolver(applicationSchema),
    mode: 'onTouched',
    defaultValues: {
      dateOfBirth: user.dateOfBirth ?? '',
      nationalId: '',
      nationalIdIssueDate: '',
      permanentAddress: '',
      phone: user.phone ?? '',
      bankName: '',
      bankAccountNumber: '',
      bankAccountHolder: '',
      businessName: '',
      registeredAddress: '',
      businessSector: 'Kinh doanh sân thể thao',
      businessCapital: '',
      employeeCount: '',
      establishmentSubject: 'Cá nhân',
      proposedVenueName: '',
      proposedVenueAddress: '',
      sportIds: [],
      proposedAreaM2: '',
      proposedCourtCount: '',
      openingHours: '06:00–22:00 hằng ngày',
      facilityDescription: '',
      documents: {
        BUSINESS_REGISTRATION: '',
        LAND_USE_OR_LEASE: '',
        FIRE_SAFETY: '',
        FACILITY_EQUIPMENT: '',
      },
    },
  })
  const { errors } = form.formState
  const values = form.watch()

  const submit = useMutation({
    mutationFn: (data: ApplicationValues) => ownerApplicationApi.submit(toApplicationRequest(data)),
    onSuccess: onSubmitted,
    onError: (error) =>
      form.setError('root', {
        message:
          error instanceof ApiError && error.is('OWNER_APPLICATION_PENDING')
            ? 'Bạn đang có một hồ sơ chờ duyệt, chưa thể nộp hồ sơ mới.'
            : errorMessage(error),
      }),
  })

  const next = async () => {
    const ok = await form.trigger(STEPS[step]!.fields)
    if (ok) setStep((value) => Math.min(value + 1, STEPS.length - 1))
  }

  const text = (name: keyof ApplicationValues, label: string, props: Record<string, unknown> = {}) => (
    <FormField
      label={label}
      htmlFor={`app-${name}`}
      error={(errors[name] as { message?: string } | undefined)?.message}
      required
    >
      <Input id={`app-${name}`} aria-invalid={!!errors[name]} {...props} {...form.register(name)} />
    </FormField>
  )

  return (
    <div className="space-y-6">
      <ol className="flex flex-wrap gap-2" aria-label="Các bước">
        {STEPS.map((item, index) => (
          <li
            key={item.title}
            aria-current={index === step ? 'step' : undefined}
            className={cn(
              'flex items-center gap-2 rounded-full border px-3 py-1 text-sm',
              index === step && 'border-foreground bg-foreground text-background',
              index < step && 'border-court-green text-court-green',
            )}
          >
            {index < step ? <Check className="size-3.5" /> : <span className="tabular">{index + 1}</span>}
            {item.title}
          </li>
        ))}
      </ol>

      <form
        noValidate
        onSubmit={(event) => {
          event.preventDefault()
          if (step < STEPS.length - 1) void next()
          else void form.handleSubmit((data) => submit.mutate(data))()
        }}
        className="space-y-5"
      >
        {step === 0 && (
          <Section title="Thông tin cá nhân" description={`Người nộp: ${user.fullName} (${user.email})`}>
            <div className="grid gap-4 sm:grid-cols-2">
              {text('dateOfBirth', 'Ngày sinh', { type: 'date' })}
              {text('phone', 'Số điện thoại', { type: 'tel' })}
              {text('nationalId', 'Số CCCD', { inputMode: 'numeric', maxLength: 12 })}
              {text('nationalIdIssueDate', 'Ngày cấp CCCD', { type: 'date' })}
            </div>
            {text('permanentAddress', 'Địa chỉ thường trú')}
            <p className="pt-2 font-medium">Tài khoản nhận tiền</p>
            <p className="text-sm text-muted-foreground">Tiền đặt sân chuyển thẳng vào tài khoản này.</p>
            <div className="grid gap-4 sm:grid-cols-3">
              {text('bankName', 'Ngân hàng')}
              {text('bankAccountNumber', 'Số tài khoản', { inputMode: 'numeric' })}
              {text('bankAccountHolder', 'Chủ tài khoản')}
            </div>
          </Section>
        )}

        {step === 1 && (
          <Section title="Hộ kinh doanh">
            {text('businessName', 'Tên hộ kinh doanh')}
            {text('registeredAddress', 'Địa chỉ trụ sở')}
            <div className="grid gap-4 sm:grid-cols-2">
              {text('businessSector', 'Ngành nghề kinh doanh')}
              {text('establishmentSubject', 'Chủ thể thành lập')}
              {text('businessCapital', 'Vốn kinh doanh (đồng)', { inputMode: 'numeric' })}
              {text('employeeCount', 'Số lao động', { inputMode: 'numeric' })}
            </div>
          </Section>
        )}

        {step === 2 && (
          <Section title="Cơ sở và sân">
            {text('proposedVenueName', 'Tên sân / cơ sở')}
            {text('proposedVenueAddress', 'Địa chỉ cụ thể nơi đặt sân')}
            <fieldset className="space-y-2">
              <legend className="text-sm font-medium">
                Loại hình sân <span className="text-destructive">*</span>
              </legend>
              <div className="flex flex-wrap gap-2">
                {sports?.map((sport) => {
                  const checked = values.sportIds.includes(sport.id)
                  return (
                    <label
                      key={sport.id}
                      className={cn(
                        'flex cursor-pointer items-center gap-2 rounded-md border px-3 py-2 text-sm',
                        checked && 'border-foreground',
                      )}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() =>
                          form.setValue(
                            'sportIds',
                            checked
                              ? values.sportIds.filter((id) => id !== sport.id)
                              : [...values.sportIds, sport.id],
                            { shouldValidate: true },
                          )
                        }
                      />
                      {sport.name}
                    </label>
                  )
                })}
              </div>
              {errors.sportIds && <p className="text-sm text-destructive">{errors.sportIds.message}</p>}
            </fieldset>
            <div className="grid gap-4 sm:grid-cols-3">
              {text('proposedCourtCount', 'Số lượng sân', { inputMode: 'numeric' })}
              {text('proposedAreaM2', 'Diện tích mặt bằng (m²)', { inputMode: 'numeric' })}
              {text('openingHours', 'Thời gian hoạt động')}
            </div>
            <FormField
              label="Dịch vụ đính kèm, tiện ích"
              htmlFor="app-facility"
              error={errors.facilityDescription?.message}
            >
              <Textarea id="app-facility" rows={4} {...form.register('facilityDescription')} />
            </FormField>
          </Section>
        )}

        {step === 3 && (
          <Section
            title="Giấy tờ đính kèm"
            description="Ảnh chụp rõ nét hoặc tệp PDF, mỗi tệp tối đa 5 MB. Giấy tờ chỉ quản trị viên xem được."
          >
            {DOCUMENT_TYPES.map((type) => (
              <FormField
                key={type}
                label={OWNER_DOCUMENT_LABEL[type]}
                error={errors.documents?.[type]?.message}
                required
              >
                <FileUpload
                  purpose="OWNER_DOCUMENT"
                  kind="document"
                  invalid={!!errors.documents?.[type]}
                  value={files[type] ? [files[type]!] : []}
                  onChange={(list) => {
                    setFiles((current) => ({ ...current, [type]: list[0] }))
                    form.setValue(`documents.${type}`, list[0]?.id ?? '', { shouldValidate: true })
                  }}
                />
              </FormField>
            ))}
          </Section>
        )}

        {step === 4 && (
          <Section
            title="Xem lại hồ sơ"
            description="Kiểm tra lại thông tin trước khi gửi. Có thể quay lại để sửa."
          >
            <DetailList
              items={[
                ['Ngày sinh', formatDate(values.dateOfBirth)],
                [
                  'CCCD',
                  `${values.nationalId} · cấp ngày ${values.nationalIdIssueDate ? formatDate(values.nationalIdIssueDate) : ''}`,
                ],
                ['Thường trú', values.permanentAddress],
                ['Điện thoại', values.phone],
                [
                  'Nhận tiền',
                  `${values.bankName} · ${values.bankAccountNumber} · ${values.bankAccountHolder}`,
                ],
                ['Hộ kinh doanh', `${values.businessName} — ${values.registeredAddress}`],
                ['Ngành nghề', values.businessSector],
                [
                  'Vốn · lao động',
                  `${values.businessCapital ? formatVnd(Number(values.businessCapital)) : ''} · ${values.employeeCount} người`,
                ],
                ['Chủ thể', values.establishmentSubject],
                ['Cơ sở', `${values.proposedVenueName} — ${values.proposedVenueAddress}`],
                [
                  'Loại hình',
                  sports
                    ?.filter((sport) => values.sportIds.includes(sport.id))
                    .map((sport) => sport.name)
                    .join(', '),
                ],
                ['Quy mô', `${values.proposedCourtCount} sân · ${values.proposedAreaM2} m²`],
                ['Hoạt động', values.openingHours],
                ['Tiện ích', values.facilityDescription || 'Không có'],
                [
                  'Giấy tờ',
                  DOCUMENT_TYPES.map((type) => files[type]?.fileName ?? '')
                    .filter(Boolean)
                    .join(', '),
                ],
              ]}
            />
          </Section>
        )}

        {errors.root && <FormAlert>{errors.root.message}</FormAlert>}

        <div className="flex flex-wrap justify-between gap-2">
          <Button type="button" variant="outline" disabled={step === 0} onClick={() => setStep(step - 1)}>
            <ChevronLeft />
            Quay lại
          </Button>
          {step < STEPS.length - 1 ? (
            <Button type="submit">
              Tiếp tục
              <ChevronRight />
            </Button>
          ) : (
            <Button type="submit" disabled={submit.isPending}>
              {submit.isPending && <Loader2 className="animate-spin" />}
              Gửi hồ sơ
            </Button>
          )}
        </div>
      </form>
    </div>
  )
}

function Section({
  title,
  description,
  children,
}: {
  title: string
  description?: string
  children: ReactNode
}) {
  return (
    <section className="space-y-4 rounded-md border bg-card p-4 sm:p-6">
      <div>
        <h2 className="text-lg font-semibold">{title}</h2>
        {description && <p className="text-sm text-muted-foreground">{description}</p>}
      </div>
      {children}
    </section>
  )
}
