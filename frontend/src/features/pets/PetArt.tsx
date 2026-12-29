import { colors, type Pet } from './petApi';

const ears = {
  cat: 'M51 87L51 25Q73 26 96 56H144Q168 26 189 25L189 90',
  dog: 'M86 60Q18 6 22 118Q34 152 68 108M154 60Q222 6 218 118Q206 152 172 108',
  rabbit: 'M78 75C12 -21 100 -22 104 65M136 65C140 -22 228 -21 162 75',
  bear: 'M56 88A31 31 0 1 1 97 59M143 59A31 31 0 1 1 184 88',
};

function BooksAndBird({ color }: { color: string }) {
  return (
    <g stroke="#192947" strokeWidth="4" strokeLinejoin="round" strokeLinecap="round">
    <g fill="white">
    <path d="M54 271H340V306H54Q27 287 54 271Z" fill="#8b7bed"/>
    <path d="M86 277H339V300H86Z"/>
    <path d="M67 238H311Q340 253 311 271H67Z" fill="#43cdad"/>
    <path d="M67 244H277V265H67Z"/>
    <path d="M318 281H260M90 252H163" strokeWidth="2"/>
    </g>
    <path fill={color} d="M316 177L385 193L311 214L331 225L267 226Z"/>
    <path d="M142 216Q102 188 124 129Q128 72 183 54L170 29Q192 26 211 48Q231 19 250 26L242 48Q310 54 316 133Q342 222 251 231Q184 239 142 216Z" fill={color}/>
    <path d="M133 148Q154 119 209 141Q264 162 269 222Q134 256 133 148" stroke="none" fill="#fffdf6"/>
    <path fill="#ff913b" d="M162 124L74 151L157 158L179 143Z"/>
    <path d="M89 150L155 146"/>
    <ellipse className="pet-eye" cx="137" cy="113" rx="8" ry="13" fill="#192947"/>
    <circle cx="135" cy="109" r="3" fill="white" stroke="none"/>
    <ellipse className="pet-eye" cx="227" cy="113" rx="8" ry="13" fill="#192947"/>
    <circle cx="225" cy="109" r="3" fill="white" stroke="none"/>
    <path fill="#fe8b59" d="M168 236q9 -24 28 -6l6 6ZM222 236q15 -28 35 0Z"/>
    <g transform="rotate(32 295 140)">
    <rect x="282" y="32" width="22" height="170" rx="4" fill="#ff8051"/>
    <path d="M282 202L293 228L304 202Z" fill="white"/>
    <path d="M282 54H304"/>
    </g>
    <path fill={color} d="M258 154Q269 135 299 159Q322 180 276 201Q248 207 258 154Z"/>
    <path d="M49 96L76 103M66 65L85 83M358 234L377 253M342 245L348 266"/>
    <path fill="white" d="M95 15Q96 34 115 35Q97 36 95 56Q94 37 75 35Q94 35 95 15ZM363 81Q365 106 391 107Q365 109 363 134Q361 111 337 107Q360 104 363 81Z"/>
    </g>
  );
}

export function PetArt({ pet }: { pet: Pet }) {
  const color = colors[pet.coat];
  const bird = pet.species === 'bird';
  return (
    <svg className="pet-art" aria-hidden="true" viewBox={bird ? '22 -10 380 330' : '0 -12 240 224'}
      stroke="#16294c" strokeWidth="3.5" strokeLinejoin="round" strokeLinecap="round" fill={color}>
      {pet.species === 'bird' ? <BooksAndBird color={color} /> : <>
        <ellipse cx="120" cy="191" rx="92" ry="8" fill="#16294c15" stroke="none" />
        <path d={ears[pet.species]} />
        <path d="M48 124Q33 52 120 52Q207 52 192 124Q185 160 120 161Q55 160 48 124Z" />
        <path fill="white" stroke="none" d="M75 138Q78 98 120 105Q162 98 165 138L120 156Z" />
        <path d="M62 142Q88 129 120 148Q152 129 178 142V189Q150 179 120 196Q90 179 62 189Z" fill="#4979ff" />
        <path d="M69 132Q91 125 120 141Q149 125 171 132V181Q149 174 120 188Q91 174 69 181Z" fill="white" />
        <path d="M120 143V187M89 148L106 153M134 153L154 148M134 162L150 158" fill="none" />
        <ellipse cx="65" cy="158" rx="16" ry="13" /><ellipse cx="175" cy="158" rx="16" ry="13" />
        <g fill="#16294c">
          <ellipse className="pet-eye" cx="90" cy="99" rx="5" ry="8" />
          <ellipse className="pet-eye" cx="150" cy="99" rx="5" ry="8" />
          <path d="M116 111H124L120 115Z" />
        </g>
        <path d="M109 119Q115 125 120 116Q125 125 131 119" fill="none" />
        <path d="M70 116h10M160 116h10" stroke="#f38882" strokeWidth="7" />
        <path d="M210 43l4 11 11 4-11 4-4 11-4-11-11-4 11-4Z" fill="#ffe25d" />
      </>}
      <g transform={bird ? (pet.accessory === 'glasses' ? 'translate(9 -40) scale(1.5)' : 'translate(46 0) scale(1.35)') : undefined}>
        {pet.accessory === 'glasses' && <g fill="white" fillOpacity=".22">
          <circle cx="90" cy="100" r="27" /><circle cx="150" cy="100" r="27" /><path d="M117 100h6" />
        </g>}
        {pet.accessory === 'bow' && <g fill="#ff7587" transform="rotate(15 159 50)">
          <path d="M158 52L133 35Q123 49 133 69L158 52L183 69Q193 49 183 35Z" />
          <circle cx="158" cy="52" r="8" fill="#ffdf65" />
        </g>}
        {pet.accessory === 'hat' && <g fill="#ffdf65">
          <path d="M67 58Q120 -42 173 58Z" /><rect x="61" y="51" width="118" height="20" rx="10" />
          <circle cx="120" cy="9" r="12" fill="#ff8955" />
        </g>}
      </g>
    </svg>
  );
}
