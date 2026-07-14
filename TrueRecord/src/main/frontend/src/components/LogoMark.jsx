// Two overlapping record cards, offset like a stack of duplicate entries
// about to be merged - the platform's actual job, rendered as a mark.
export default function LogoMark({ size = 26 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 26 26" fill="none" xmlns="http://www.w3.org/2000/svg">
      <rect x="2" y="5" width="16" height="12" rx="2.5" fill="#2A3038" />
      <rect x="8" y="9" width="16" height="12" rx="2.5" fill="#3E6DF2" />
      <line x1="11.5" y1="13" x2="19.5" y2="13" stroke="#0F1216" strokeWidth="1.4" strokeLinecap="round" />
      <line x1="11.5" y1="16" x2="16.5" y2="16" stroke="#0F1216" strokeWidth="1.4" strokeLinecap="round" opacity="0.7" />
    </svg>
  );
}
