/** Shows an ISO date from the API in the reader's own language and time zone. */
export function formatDate(date: string): string {
    return new Date(date).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}
