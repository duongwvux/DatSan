import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Loader2, X } from 'lucide-react'
import { lazy, Suspense, useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import {
  HANOI_DISTRICTS,
  ownerVenueApi,
  venueQueries,
  type GeoPoint,
  type OwnerVenue,
} from '@/entities/venue'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { errorMessage, type UploadedFile } from '@/shared/api'
import {
  Button,
  Card,
  CardContent,
  CardHeader,
  CardTitle,
  FileUpload,
  FormField,
  Input,
  NativeSelect,
  PageHeader,
  Skeleton,
  Textarea,
} from '@/shared/ui'

const LocationPicker = lazy(() =>
  import('@/shared/map').then((module) => ({ default: module.LocationPicker })),
)

function VenueInfoForm({ venue }: { venue: OwnerVenue }) {
  const queryClient = useQueryClient()
  const [name, setName] = useState(venue.name)
  const [address, setAddress] = useState(venue.address)
  const [district, setDistrict] = useState(venue.district)
  const [description, setDescription] = useState(venue.description)
  const [amenities, setAmenities] = useState(venue.amenities.join('\n'))
  const [location, setLocation] = useState<GeoPoint | null>(venue.location)
  const [images, setImages] = useState(venue.images)
  const [uploads, setUploads] = useState<UploadedFile[]>([])

  const save = useMutation({
    mutationFn: () =>
      ownerVenueApi.update({
        name: name.trim(),
        address: address.trim(),
        district,
        description: description.trim(),
        amenities: amenities
          .split('\n')
          .map((item) => item.trim())
          .filter(Boolean),
        location,
        imageUploadIds: [...images.map((image) => image.id), ...uploads.map((file) => file.id)],
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(venueQueries.owner().queryKey, updated)
      void queryClient.invalidateQueries({ queryKey: venueQueries.all() })
      setImages(updated.images)
      setUploads([])
      toast.success('Đã lưu thông tin địa điểm.')
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!name.trim() || !address.trim()) {
      toast.error('Tên và địa chỉ không được để trống.')
      return
    }
    save.mutate()
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      <FormField label="Tên địa điểm" htmlFor="venue-name" required>
        <Input id="venue-name" value={name} onChange={(event) => setName(event.target.value)} />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-[2fr_1fr]">
        <FormField label="Địa chỉ" htmlFor="venue-address" required>
          <Input id="venue-address" value={address} onChange={(event) => setAddress(event.target.value)} />
        </FormField>
        <FormField label="Quận / huyện" htmlFor="venue-district">
          <NativeSelect
            id="venue-district"
            value={district}
            onChange={(event) => setDistrict(event.target.value)}
          >
            {HANOI_DISTRICTS.map((item) => (
              <option key={item} value={item}>
                {item}
              </option>
            ))}
          </NativeSelect>
        </FormField>
      </div>
      <FormField label="Mô tả" htmlFor="venue-description">
        <Textarea
          id="venue-description"
          rows={4}
          value={description}
          onChange={(event) => setDescription(event.target.value)}
        />
      </FormField>
      <FormField label="Tiện ích, dịch vụ (mỗi dòng một mục)" htmlFor="venue-amenities">
        <Textarea
          id="venue-amenities"
          rows={4}
          value={amenities}
          onChange={(event) => setAmenities(event.target.value)}
        />
      </FormField>

      <FormField label="Ảnh địa điểm">
        {images.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {images.map((image) => (
              <div key={image.id} className="relative">
                <img src={image.url} alt="" className="h-20 w-28 rounded-md object-cover" />
                <button
                  type="button"
                  aria-label="Bỏ ảnh"
                  onClick={() => setImages(images.filter((item) => item.id !== image.id))}
                  className="absolute top-1 right-1 rounded-full bg-background/90 p-0.5"
                >
                  <X className="size-3.5" />
                </button>
              </div>
            ))}
          </div>
        )}
        <FileUpload
          purpose="VENUE_IMAGE"
          kind="image"
          value={uploads}
          onChange={setUploads}
          maxFiles={8}
          label="Thêm ảnh"
        />
      </FormField>

      <FormField
        label="Vị trí trên bản đồ"
        hint={location ? `Đã chọn: ${location.lat}, ${location.lng}` : 'Bấm lên bản đồ để đặt vị trí sân.'}
      >
        <Suspense fallback={<Skeleton className="h-72 w-full" />}>
          <LocationPicker value={location} onChange={setLocation} />
        </Suspense>
      </FormField>

      <Button type="submit" disabled={save.isPending}>
        {save.isPending && <Loader2 className="animate-spin" />}
        Lưu thông tin
      </Button>
    </form>
  )
}

function PayoutForm({ venue }: { venue: OwnerVenue }) {
  const queryClient = useQueryClient()
  const [bankName, setBankName] = useState(venue.payoutAccount?.bankName ?? '')
  const [accountNumber, setAccountNumber] = useState('')
  const [accountHolder, setAccountHolder] = useState(venue.payoutAccount?.accountHolder ?? '')
  const save = useMutation({
    mutationFn: () =>
      ownerVenueApi.setPayoutAccount({
        bankName: bankName.trim(),
        accountNumber: accountNumber.trim(),
        accountHolder: accountHolder.trim().toUpperCase(),
      }),
    onSuccess: (updated) => {
      queryClient.setQueryData(venueQueries.owner().queryKey, updated)
      setAccountNumber('')
      toast.success('Đã cập nhật tài khoản nhận tiền.')
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  const valid = bankName.trim() && /^\d{6,20}$/.test(accountNumber.trim()) && accountHolder.trim()

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault()
        if (valid) save.mutate()
      }}
      className="space-y-4"
    >
      {venue.payoutAccount && (
        <p className="rounded-md bg-muted px-3 py-2 text-sm">
          Đang dùng: {venue.payoutAccount.bankName} · {venue.payoutAccount.accountNumberMasked} ·{' '}
          {venue.payoutAccount.accountHolder}
        </p>
      )}
      <div className="grid gap-4 sm:grid-cols-3">
        <FormField label="Ngân hàng" htmlFor="payout-bank" required>
          <Input id="payout-bank" value={bankName} onChange={(event) => setBankName(event.target.value)} />
        </FormField>
        <FormField label="Số tài khoản" htmlFor="payout-number" required hint="6–20 chữ số">
          <Input
            id="payout-number"
            inputMode="numeric"
            value={accountNumber}
            onChange={(event) => setAccountNumber(event.target.value.replace(/\D/g, ''))}
          />
        </FormField>
        <FormField label="Chủ tài khoản" htmlFor="payout-holder" required>
          <Input
            id="payout-holder"
            value={accountHolder}
            onChange={(event) => setAccountHolder(event.target.value)}
          />
        </FormField>
      </div>
      <p className="text-sm text-muted-foreground">
        Tiền khách chuyển khoản vào thẳng tài khoản này. Thay đổi áp dụng cho các mã QR tạo sau.
      </p>
      <Button type="submit" variant="outline" disabled={!valid || save.isPending}>
        {save.isPending && <Loader2 className="animate-spin" />}
        Cập nhật tài khoản nhận tiền
      </Button>
    </form>
  )
}

/** UC-10 — địa điểm (GET/PATCH /owner/venue) và tài khoản nhận tiền (PUT /owner/venue/payout-account). */
export function OwnerVenuePage() {
  return (
    <OwnerVenueGuard>
      {(venue) => (
        <div className="max-w-4xl space-y-6">
          <PageHeader title="Địa điểm" description="Thông tin hiển thị trên trang sân của bạn." />
          <Card>
            <CardHeader>
              <CardTitle>Thông tin địa điểm</CardTitle>
            </CardHeader>
            <CardContent>
              <VenueInfoForm venue={venue} />
            </CardContent>
          </Card>
          <Card>
            <CardHeader>
              <CardTitle>Tài khoản nhận tiền</CardTitle>
            </CardHeader>
            <CardContent>
              <PayoutForm venue={venue} />
            </CardContent>
          </Card>
        </div>
      )}
    </OwnerVenueGuard>
  )
}
