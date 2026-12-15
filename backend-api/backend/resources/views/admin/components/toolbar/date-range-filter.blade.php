{{--
    Komponen Filter Rentang Tanggal & Waktu reusable berbasis [data-dropdown].
    Props:
      - $action: URL tujuan form (mis. route('admin.accounts'))
      - $from: nilai query 'from' saat ini (string|null)
      - $to: nilai query 'to' saat ini (string|null)
--}}
@php
    $fromVal = (string) ($from ?? request('from', ''));
    $toVal = (string) ($to ?? request('to', ''));
    $hasDateFilter = $fromVal !== '' || $toVal !== '';
    $preservedQuery = request()->query();
    unset($preservedQuery['page'], $preservedQuery['from'], $preservedQuery['to']);
    $resetUrl = $action . (empty($preservedQuery) ? '' : '?' . http_build_query($preservedQuery));
@endphp

<div class="relative flex-shrink-0" data-dropdown>
    <button type="button"
            data-dropdown-trigger
            aria-expanded="false"
            aria-haspopup="dialog"
            class="h-12 min-w-[160px] pl-4 pr-3.5 rounded-full bg-white dark:bg-[#1E1E20] text-sm font-medium flex items-center justify-between gap-2.5 border {{ $hasDateFilter ? 'border-[#BA18F5]/60 text-[#BA18F5] dark:text-[#D55BFF]' : 'border-[#E5E7EB] dark:border-[#2D2D30] text-[#0F172A] dark:text-white' }} hover:border-[#BA18F5]/60 focus:outline-none focus:ring-2 focus:ring-[#BA18F5]/30 shadow-2xs transition-all cursor-pointer select-none">
        <span class="inline-flex items-center gap-2 truncate">
            <svg class="w-4 h-4 flex-shrink-0 {{ $hasDateFilter ? 'text-[#BA18F5] dark:text-[#D55BFF]' : 'text-[#94A3B8] dark:text-[#71717A]' }}" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z"></path>
            </svg>
            <span class="truncate">{{ __('admin.common.date_range') }}</span>
        </span>
        <svg data-dropdown-chevron class="w-4 h-4 text-[#94A3B8] dark:text-[#71717A] transition-transform duration-200 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7"></path>
        </svg>
    </button>

    <div data-dropdown-menu
         class="hidden absolute left-0 sm:left-auto sm:right-0 top-full mt-2 w-72 max-w-[calc(100vw-2rem)] bg-white dark:bg-[#1E1E20] border border-[#E5E7EB] dark:border-[#2D2D30] rounded-2xl shadow-xl shadow-black/10 dark:shadow-black/40 p-4 z-30">
        <form method="GET" action="{{ $action }}" class="space-y-3.5">
            @foreach ($preservedQuery as $key => $val)
                @if (is_scalar($val) && (string) $val !== '')
                    <input type="hidden" name="{{ $key }}" value="{{ $val }}">
                @endif
            @endforeach

            <div>
                <label class="block text-[11px] font-semibold uppercase tracking-wider text-[#64748B] dark:text-[#A1A1AA] mb-1.5">
                    {{ __('admin.common.date_from') }}
                </label>
                <input type="datetime-local"
                       name="from"
                       value="{{ $fromVal }}"
                       class="w-full h-10 px-3 rounded-xl bg-gray-50 dark:bg-zinc-800 text-[#0F172A] dark:text-white border border-[#E5E7EB] dark:border-[#2D2D30] text-xs outline-none focus:border-[#BA18F5]">
            </div>

            <div>
                <label class="block text-[11px] font-semibold uppercase tracking-wider text-[#64748B] dark:text-[#A1A1AA] mb-1.5">
                    {{ __('admin.common.date_to') }}
                </label>
                <input type="datetime-local"
                       name="to"
                       value="{{ $toVal }}"
                       class="w-full h-10 px-3 rounded-xl bg-gray-50 dark:bg-zinc-800 text-[#0F172A] dark:text-white border border-[#E5E7EB] dark:border-[#2D2D30] text-xs outline-none focus:border-[#BA18F5]">
            </div>

            <div class="flex items-center justify-between gap-2 pt-2 border-t border-[#E5E7EB] dark:border-[#2D2D30]">
                <a href="{{ $resetUrl }}"
                   class="h-9 px-3.5 rounded-full text-xs font-medium text-[#64748B] dark:text-[#A1A1AA] hover:bg-gray-100 dark:hover:bg-zinc-800 inline-flex items-center justify-center transition-colors">
                    {{ __('admin.common.reset_filter') }}
                </a>
                <button type="submit"
                        class="h-9 px-4 rounded-full bg-[#BA18F5] text-white text-xs font-semibold hover:bg-[#a112d8] transition-colors cursor-pointer">
                    {{ __('admin.common.apply') }}
                </button>
            </div>
        </form>
    </div>
</div>
