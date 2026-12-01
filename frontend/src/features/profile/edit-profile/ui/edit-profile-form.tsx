import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { Loader2 } from 'lucide-react'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import {
  GENDER_LABEL,
  dateOfBirthSchema,
  fullNameSchema,
  phoneSchema,
  sessionApi,
  useSessionStore,
  type CurrentUser,
  type Gender,
} from '@/entities/session'
import { ApiError, errorMessage, type UploadedFile } from '@/shared/api'
import {
  Avatar,
  AvatarFallback,
  AvatarImage,
  Button,
  FileUpload,
  FormAlert,
  FormField,
  Input,
  NativeSelect,
} from '@/shared/ui'

const schema = z.object({
  fullName: fullNameSchema,
  gender: z.enum(['MALE', 'FEMALE', 'OTHER', '']),
  dateOfBirth: z.union([z.literal(''), dateOfBirthSchema]),
  contactAddress: z.string().trim().max(255, 'Địa chỉ quá dài'),
  phone: phoneSchema,
})
type Values = z.input<typeof schema>

function initials(name: string) {
  return name
    .split(/\s+/)
    .slice(-2)
    .map((part) => part[0])
    .join('')
    .toUpperCase()
}

/** PATCH /users/me — không sửa email, vai trò. Ảnh đại diện tải qua POST /uploads rồi gửi `avatarUploadId`. */
export function EditProfileForm({ user }: { user: CurrentUser }) {
  const setUser = useSessionStore((state) => state.setUser)
  const [avatar, setAvatar] = useState<UploadedFile[]>([])
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      fullName: user.fullName,
      gender: user.gender ?? '',
      dateOfBirth: user.dateOfBirth ?? '',
      contactAddress: user.contactAddress ?? '',
      phone: user.phone ?? '',
    },
  })
  const { errors, isDirty } = form.formState

  const save = useMutation({
    mutationFn: (values: Values) =>
      sessionApi.updateProfile({
        fullName: values.fullName.trim(),
        gender: (values.gender || undefined) as Gender | undefined,
        dateOfBirth: values.dateOfBirth || undefined,
        contactAddress: values.contactAddress.trim(),
        phone: values.phone.trim(),
        ...(avatar[0] ? { avatarUploadId: avatar[0].id } : {}),
      }),
    onSuccess: (updated) => {
      setUser(updated)
      setAvatar([])
      form.reset({
        fullName: updated.fullName,
        gender: updated.gender ?? '',
        dateOfBirth: updated.dateOfBirth ?? '',
        contactAddress: updated.contactAddress ?? '',
        phone: updated.phone ?? '',
      })
      toast.success('Đã lưu hồ sơ.')
    },
    onError: (error) => {
      if (error instanceof ApiError && error.is('PHONE_ALREADY_EXISTS'))
        return form.setError('phone', { message: 'Số điện thoại này đã có tài khoản khác dùng.' })
      form.setError('root', { message: errorMessage(error) })
    },
  })

  const preview = avatar[0]?.url ?? user.avatarUrl

  return (
    <form onSubmit={form.handleSubmit((values) => save.mutate(values))} className="space-y-5" noValidate>
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
        <Avatar className="size-20">
          {preview && <AvatarImage src={preview} alt="" />}
          <AvatarFallback className="bg-court-green text-lg text-white">
            {initials(user.fullName)}
          </AvatarFallback>
        </Avatar>
        <FileUpload
          purpose="AVATAR"
          kind="image"
          value={avatar}
          onChange={setAvatar}
          label="Đổi ảnh đại diện"
          className="flex-1"
        />
      </div>

      <FormField label="Họ và tên" htmlFor="profile-name" error={errors.fullName?.message} required>
        <Input id="profile-name" {...form.register('fullName')} />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Giới tính" htmlFor="profile-gender">
          <NativeSelect id="profile-gender" {...form.register('gender')}>
            <option value="">Chưa chọn</option>
            {(Object.keys(GENDER_LABEL) as Gender[]).map((gender) => (
              <option key={gender} value={gender}>
                {GENDER_LABEL[gender]}
              </option>
            ))}
          </NativeSelect>
        </FormField>
        <FormField label="Ngày sinh" htmlFor="profile-dob" error={errors.dateOfBirth?.message}>
          <Input id="profile-dob" type="date" {...form.register('dateOfBirth')} />
        </FormField>
      </div>
      <FormField label="Địa chỉ liên hệ" htmlFor="profile-address" error={errors.contactAddress?.message}>
        <Input id="profile-address" {...form.register('contactAddress')} />
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Số điện thoại" htmlFor="profile-phone" error={errors.phone?.message} required>
          <Input id="profile-phone" type="tel" {...form.register('phone')} />
        </FormField>
        <FormField label="Email" htmlFor="profile-email" hint="Email dùng để đăng nhập, không đổi được.">
          <Input id="profile-email" value={user.email} disabled readOnly />
        </FormField>
      </div>
      {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
      <Button type="submit" disabled={save.isPending || (!isDirty && avatar.length === 0)}>
        {save.isPending && <Loader2 className="animate-spin" />}
        Lưu thay đổi
      </Button>
    </form>
  )
}
