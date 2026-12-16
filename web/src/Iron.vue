<template>
  <svg viewBox="0 0 360 200" aria-hidden="true" class="iron">
    <defs>
      <linearGradient id="tread" x2="0" y2="1">
        <stop stop-color="#ff8980" />
        <stop offset=".08" stop-color="#e94136" />
        <stop offset=".36" stop-color="#941914" />
        <stop offset=".58" stop-color="#4f0c10" />
        <stop offset="1" stop-color="#17090c" />
      </linearGradient>
      <linearGradient id="rim" x2=".95" y2=".6">
        <stop stop-color="#ff7866" />
        <stop offset=".28" stop-color="#ee3427" />
        <stop offset="1" stop-color="#740e12" />
      </linearGradient>
      <linearGradient id="chrome" x2="0" y2="1">
        <stop stop-color="#232427" />
        <stop offset=".17" stop-color="#ffb5a2" />
        <stop offset=".29" stop-color="#f8e6e2" />
        <stop offset=".41" stop-color="#a4807d" />
        <stop offset=".65" stop-color="#302327" />
        <stop offset=".85" stop-color="#131317" />
        <stop offset="1" stop-color="#9d5148" />
      </linearGradient>
      <pattern id="grip" width="5" height="5" patternUnits="userSpaceOnUse">
        <path d="M0 0L5 5M0 5L5 0" stroke="#1b1515" stroke-width=".8" />
      </pattern>
    </defs>
    <g transform="translate(220 96) rotate(-23)">
      <rect x="-270" y="-8" width="278" height="16" fill="url(#chrome)" />
      <rect x="-260" y="-8" width="149" height="16" fill="url(#grip)" />
      <rect
        x="-106"
        y="-18"
        width="30"
        height="36"
        rx="4"
        fill="url(#chrome)"
      />
      <g
        v-for="i in 3"
        :key="i"
        :transform="'translate(' + (-84 + i * 26) + ' 0)'"
      >
        <path
          d="M-21 -94H0V94H-21A64 94 0 1 1-21 -94"
          fill="url(#tread)"
          stroke="#280409"
          stroke-width="2"
        />
        <ellipse
          rx="64"
          ry="94"
          fill="url(#rim)"
          stroke="#30070a"
          stroke-width="2"
        />
        <ellipse
          rx="60"
          ry="89"
          fill="none"
          stroke="#ff8374"
          stroke-width="1.5"
        />
        <ellipse
          rx="49"
          ry="73"
          fill="#841418"
          stroke="#6b0709"
          stroke-width="3"
        />
        <ellipse
          rx="45"
          ry="68"
          fill="url(#rim)"
          stroke="#ec4134"
          stroke-width="2"
        />
        <ellipse
          rx="27"
          ry="39"
          fill="#5a1012"
          stroke="#ff6452"
          stroke-width="2"
        />
        <ellipse rx="23" ry="34" fill="url(#chrome)" />
      </g>
      <g
        transform="translate(-6 0) scale(.71 1)"
        fill="#ffb09c"
        font-style="italic"
        font-family="Barlow Condensed"
        font-weight="800"
        text-anchor="middle"
      >
        <text y="-47" font-size="24">RPE 11</text>
        <text y="61" font-size="21">25 KG</text>
      </g>
      <path
        d="M-5 -19H129V19H-5A13 19 0 1 1-5 -19"
        fill="url(#chrome)"
        stroke="#4b1f1b"
      />
      <path
        v-for="i in 30"
        :key="i"
        :d="'M' + (20 + i * 3.4) + ' -18q-14 17 0 36'"
        fill="none"
        stroke="#230e0e"
        opacity=".37"
      />
      <ellipse
        cx="129"
        rx="12"
        ry="19"
        fill="#34262b"
        stroke="#e08271"
        stroke-width="2"
      />
      <ellipse cx="130" rx="7" ry="12" fill="#0b0c10" />
    </g>
  </svg>
</template>
