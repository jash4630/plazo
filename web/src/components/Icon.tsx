const PATHS = {
  tasks: 'M4 6l1.5 1.5L8 5M4 12l1.5 1.5L8 11M4 18l1.5 1.5L8 17M12 6h8M12 12h8M12 18h8',
  calendar: 'M5 5h14v15H5zM5 10h14M9 3v4M15 3v4',
  inbox: 'M4 13l3-8h10l3 8v6H4zM4 13h5l1 3h4l1-3h5',
  sent: 'M4 12l16-7-6 15-3-6z',
  history: 'M4 12a8 8 0 1 0 3-6.2M4 4v4h4M12 8v4l3 2',
  people: 'M9 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM3 20c0-4 3-6 6-6s6 2 6 6M16 5a3 3 0 0 1 0 6M17.500 14.300c2 .7 3.500 2.700 3.500 5.700',
  bell: 'M6 17V11a6 6 0 0 1 12 0v6l1.500 1.500h-15zM10 21h4',
  plus: 'M12 5v14M5 12h14', close: 'M6 6l12 12M18 6L6 18', search: 'M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM16 16l4 4',
  left: 'M14 6l-6 6 6 6', right: 'M10 6l6 6-6 6', repeat: 'M4 11V9a3 3 0 0 1 3-3h12M16 3l3 3-3 3M20 13v2a3 3 0 0 1-3 3H5M8 21l-3-3 3-3',
  clip: 'M8 12l6-6a3 3 0 0 1 4 4l-8 8a5 5 0 0 1-7-7l8-8', trash: 'M5 7h14M9 7V4h6v3M7 7l1 13h8l1-13',
  eye: 'M2.5,12 C5,7 8.5,5.5 12,5.5 C15.5,5.5 19,7 21.5,12 C19,17 15.5,18.5 12,18.5 C8.5,18.5 5,17 2.5,12 Z M12,9 A3,3 0 1 1 12,15 A3,3 0 1 1 12,9 Z', eyeOff: 'M2.5,12 C5,7 8.5,5.5 12,5.5 C15.5,5.5 19,7 21.5,12 C19,17 15.5,18.5 12,18.5 C8.5,18.5 5,17 2.5,12 Z M12,9 A3,3 0 1 1 12,15 A3,3 0 1 1 12,9 Z M4,4 L20,20',
  check: 'M5 12.500l4.500 4.500L19 7',
}
export type IconName = keyof typeof PATHS
export const Icon = ({ name }: { name: IconName }) =>
  <svg className="icon" viewBox="0 0 24 24" aria-hidden="true"><path d={PATHS[name]} /></svg>
