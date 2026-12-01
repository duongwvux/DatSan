import { Link } from 'react-router'
import { routes } from '@/shared/config'
import { formatDate } from '@/shared/lib'
import { Card } from '@/shared/ui'
import type { Announcement } from '../model/types'

export function AnnouncementCard({
  announcement,
  showVenue = true,
}: {
  announcement: Announcement
  showVenue?: boolean
}) {
  return (
    <Card className="gap-0 overflow-hidden p-0 shadow-none">
      {announcement.imageUrls[0] && (
        <img
          src={announcement.imageUrls[0]}
          alt=""
          loading="lazy"
          className="aspect-[16/9] w-full object-cover"
        />
      )}
      <div className="space-y-2 p-4">
        {showVenue && (
          <Link
            to={routes.venueDetail(announcement.venueId)}
            className="text-sm font-medium text-court-green underline-offset-4 hover:underline"
          >
            {announcement.venueName}
          </Link>
        )}
        <h3 className="font-semibold">{announcement.title}</h3>
        <p className="text-sm leading-relaxed whitespace-pre-line text-muted-foreground">
          {announcement.content}
        </p>
        {announcement.visibleUntil && (
          <p className="text-xs text-muted-foreground">
            Hiển thị đến {formatDate(announcement.visibleUntil)}
          </p>
        )}
      </div>
    </Card>
  )
}
