import { http, HttpResponse } from 'msw'
import { db } from '../db'
import { api, guarded, notFound, paginate, param } from '../utils'

export const notificationHandlers = [
  http.get(
    api('/notifications'),
    guarded('MEMBER', ({ request, user }) => {
      const mine = db.notifications.filter((item) => item.userId === user.id)
      const page = paginate(
        mine.map(({ userId: _userId, ...rest }) => rest),
        new URL(request.url),
        10,
      )
      return HttpResponse.json({ ...page, unreadCount: mine.filter((item) => !item.read).length })
    }),
  ),
  http.patch(
    api('/notifications/:id'),
    guarded('MEMBER', ({ params, user }) => {
      const item = db.notifications.find(
        (entry) => entry.id === param(params, 'id') && entry.userId === user.id,
      )
      if (!item) return notFound()
      item.read = true
      const { userId: _userId, ...rest } = item
      return HttpResponse.json(rest)
    }),
  ),
]
