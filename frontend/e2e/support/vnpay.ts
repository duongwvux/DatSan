import { createHmac } from 'node:crypto'
import { E2E } from './env.ts'

/**
 * Đóng vai cổng VNPAY sandbox: đọc link thanh toán backend tạo ra, dựng kết quả giao dịch
 * và ký HMAC-SHA512 như VNPAY (cùng cách với VnpaySimulator trong test backend).
 */

/** Đoạn đường dẫn của trang thanh toán VNPAY, dùng để chặn điều hướng trong trình duyệt. */
export const VNPAY_PAY_PAGE = '**/paymentv2/vpcpay.html**'

let transactionNo = 15_000_000 + (Date.now() % 1_000_000)

export interface PaymentLink {
  txnRef: string
  amount: string
  tmnCode: string
  returnUrl: string
}

export function parsePaymentLink(paymentUrl: string): PaymentLink {
  const params = new URL(paymentUrl).searchParams
  const get = (name: string) => {
    const value = params.get(name)
    if (!value) throw new Error(`Link VNPAY thiếu ${name}: ${paymentUrl}`)
    return value
  }
  return {
    txnRef: get('vnp_TxnRef'),
    amount: get('vnp_Amount'),
    tmnCode: get('vnp_TmnCode'),
    returnUrl: get('vnp_ReturnUrl'),
  }
}

/** Kết quả thanh toán thành công (`00`) đã ký, dùng cho cả IPN và Return URL. */
export function signedSuccess(link: PaymentLink): URLSearchParams {
  transactionNo += 1
  const params: Record<string, string> = {
    vnp_Amount: link.amount,
    vnp_BankCode: 'NCB',
    vnp_BankTranNo: `VNP${transactionNo}`,
    vnp_CardType: 'ATM',
    vnp_OrderInfo: 'Thanh toan don dat san',
    vnp_PayDate: '20261212100130',
    vnp_ResponseCode: '00',
    vnp_TmnCode: link.tmnCode,
    vnp_TransactionNo: String(transactionNo),
    vnp_TransactionStatus: '00',
    vnp_TxnRef: link.txnRef,
  }
  const signed = new URLSearchParams(params)
  signed.set('vnp_SecureHashType', 'HmacSHA512')
  signed.set(
    'vnp_SecureHash',
    createHmac('sha512', E2E.vnpayHashSecret).update(canonical(params), 'utf8').digest('hex'),
  )
  return signed
}

/** VNPAY gọi IPN từ máy chủ của cổng: gửi thẳng tới backend, không qua trình duyệt. */
export async function sendIpn(link: PaymentLink): Promise<void> {
  const response = await fetch(`${E2E.apiUrl}/api/v1/payments/vnpay/ipn?${signedSuccess(link)}`)
  const body = (await response.json()) as { RspCode: string; Message: string }
  if (body.RspCode !== '00') throw new Error(`IPN bị từ chối: ${JSON.stringify(body)}`)
}

/** Chuỗi ký: khóa sắp xếp tăng dần, bỏ giá trị rỗng, giá trị mã hóa như URLEncoder của Java. */
function canonical(params: Record<string, string>): string {
  return Object.keys(params)
    .sort()
    .filter((key) => params[key])
    .map((key) => `${key}=${javaUrlEncode(params[key]!)}`)
    .join('&')
}

function javaUrlEncode(value: string): string {
  return encodeURIComponent(value)
    .replace(/[!'()~]/g, (char) => `%${char.charCodeAt(0).toString(16).toUpperCase()}`)
    .replace(/%20/g, '+')
}
