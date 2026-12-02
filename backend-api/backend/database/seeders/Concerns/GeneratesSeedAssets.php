<?php

namespace Database\Seeders\Concerns;

use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;
use RuntimeException;

trait GeneratesSeedAssets
{
    /** @var array<string, string> */
    private array $categoryPalette = [
        'Cybersecurity' => '#0F4C81',
        'Software' => '#1D4ED8',
        'UI/UX' => '#7C3AED',
        'Videography' => '#BE185D',
        'Photography' => '#EA580C',
        '3D' => '#9333EA',
        'Animation' => '#DB2777',
        'Internet Of Things' => '#047857',
        'Automation System' => '#0F766E',
        'Game Dev' => '#4338CA',
        'Fabrication' => '#B45309',
        'Manufacturing' => '#334155',
        '2D' => '#0891B2',
        'Others' => '#6D28D9',
    ];

    /** @var array<string, string> */
    private array $categoryVideoMap = [
        '3D' => 'demo-3d-turntable.mp4',
        'Game Dev' => 'demo-3d-turntable.mp4',
        'UI/UX' => 'demo-uiux-prototype.mp4',
        'Software' => 'demo-uiux-prototype.mp4',
        'Cybersecurity' => 'demo-uiux-prototype.mp4',
        'Internet Of Things' => 'demo-iot-hardware.mp4',
        'Automation System' => 'demo-iot-hardware.mp4',
        'Fabrication' => 'demo-iot-hardware.mp4',
        'Manufacturing' => 'demo-iot-hardware.mp4',
        'Animation' => 'demo-motion-art.mp4',
        'Videography' => 'demo-motion-art.mp4',
        'Photography' => 'demo-motion-art.mp4',
        '2D' => 'demo-motion-art.mp4',
        'Others' => 'demo-motion-art.mp4',
    ];

    private int $generatedAssetCount = 0;

    private int $reusedAssetCount = 0;

    protected function resetAssetCounters(): void
    {
        $this->generatedAssetCount = 0;
        $this->reusedAssetCount = 0;
    }

    /**
     * @return array{generated: int, reused: int}
     */
    protected function getAssetCounters(): array
    {
        return [
            'generated' => $this->generatedAssetCount,
            'reused' => $this->reusedAssetCount,
        ];
    }

    protected function ensureBannerPng(string $judul, string $warnaHex, string $tipe, bool $force = false): string
    {
        $filename = $this->stableAssetName($judul, 'png');
        $relativePath = 'pameran/banner/'.$filename;
        $disk = Storage::disk('public');

        if (! $force && $disk->exists($relativePath) && $this->detectMime($disk->path($relativePath)) === 'image/png') {
            $this->reusedAssetCount++;

            return $relativePath;
        }

        $tipeLabel = match (strtolower($tipe)) {
            'kecil' => 'SMALL GALLERY',
            'sedang' => 'MEDIUM GALLERY',
            'besar' => 'BIG GALLERY',
            default => strtoupper($tipe),
        };

        $pngBinary = $this->renderArtworkPng(
            width: 1280,
            height: 720,
            title: $judul,
            subtitle: 'Pameran Virtual 3D Interaktif • Jelajahi Ruang & Karya Kuratorial',
            badge: 'PAMERAN • '.$tipeLabel,
            footer: 'VEN — VALUE EXCHANGE NETWORK',
            hexColor: $warnaHex,
            seedKey: 'banner:'.$judul,
            motifCategory: '3D',
        );

        $disk->put($relativePath, $pngBinary);
        $this->assertValidMime($disk->path($relativePath), 'image/png');
        $this->generatedAssetCount++;

        return $relativePath;
    }

    protected function ensurePosterPng(
        string $judul,
        string $kategori,
        ?string $subtitle = null,
        ?string $creatorName = null,
        ?string $warnaHex = null,
        bool $force = false,
    ): string {
        $filename = $this->stableAssetName($judul, 'png');
        $relativePath = 'karya/'.$filename;
        $disk = Storage::disk('public');

        if (! $force && $disk->exists($relativePath) && $this->detectMime($disk->path($relativePath)) === 'image/png') {
            $this->reusedAssetCount++;

            return $relativePath;
        }

        $color = $warnaHex ?? ($this->categoryPalette[$kategori] ?? '#6D28D9');
        $footer = $creatorName ? strtoupper($creatorName).' • VEN GALLERY' : 'VEN DIGITAL ARCHIVE';

        $pngBinary = $this->renderArtworkPng(
            width: 800,
            height: 1000,
            title: $judul,
            subtitle: $subtitle ?? '',
            badge: strtoupper($kategori),
            footer: $footer,
            hexColor: $color,
            seedKey: 'poster:'.$judul,
            motifCategory: $kategori,
        );

        $disk->put($relativePath, $pngBinary);
        $this->assertValidMime($disk->path($relativePath), 'image/png');
        $this->generatedAssetCount++;

        return $relativePath;
    }

    protected function ensureVideoMp4(string $judul, int $variantIndex = 0, ?string $kategori = null): string
    {
        $sourceFiles = $this->discoverSourceMp4Files();
        if (empty($sourceFiles)) {
            throw new RuntimeException(
                'Tidak ditemukan aset MP4 valid di database/seeders/assets/video/. '
                .'Tambahkan minimal satu file .mp4 valid sebelum menjalankan seeder.'
            );
        }

        // Pilih klip video yang sesuai tema kategori karya
        $sourcePath = null;
        if ($kategori !== null && isset($this->categoryVideoMap[$kategori])) {
            $preferred = database_path('seeders/assets/video'.DIRECTORY_SEPARATOR.$this->categoryVideoMap[$kategori]);
            if (is_file($preferred) && $this->detectMime($preferred) === 'video/mp4') {
                $sourcePath = $preferred;
            }
        }
        $sourcePath ??= $sourceFiles[$variantIndex % count($sourceFiles)];
        $this->assertValidMime($sourcePath, 'video/mp4');

        $filename = $this->stableAssetName($judul, 'mp4');
        $relativePath = 'karya/'.$filename;
        $disk = Storage::disk('public');

        $sourceSize = filesize($sourcePath) ?: 0;
        if (
            $disk->exists($relativePath)
            && $this->detectMime($disk->path($relativePath)) === 'video/mp4'
            && (filesize($disk->path($relativePath)) ?: 0) === $sourceSize
        ) {
            $this->reusedAssetCount++;

            return $relativePath;
        }

        $bytes = file_get_contents($sourcePath);
        if ($bytes === false || $bytes === '') {
            throw new RuntimeException("Gagal membaca file sumber MP4: {$sourcePath}");
        }

        $disk->put($relativePath, $bytes);
        $this->assertValidMime($disk->path($relativePath), 'video/mp4');
        $this->generatedAssetCount++;

        return $relativePath;
    }

    /**
     * @return list<string>
     */
    private function discoverSourceMp4Files(): array
    {
        $videoDir = database_path('seeders/assets/video');
        if (! is_dir($videoDir)) {
            return [];
        }

        $files = glob($videoDir.DIRECTORY_SEPARATOR.'*.mp4') ?: [];
        sort($files);

        return array_values(array_filter(
            $files,
            fn (string $path): bool => is_file($path) && $this->detectMime($path) === 'video/mp4'
        ));
    }

    private function stableAssetName(string $judul, string $extension): string
    {
        $slug = Str::slug(Str::limit($judul, 48, ''));
        $slug = $slug !== '' ? $slug : 'asset';
        $hash = substr(sha1($judul), 0, 8);

        return "{$slug}-{$hash}.{$extension}";
    }

    private function renderArtworkPng(
        int $width,
        int $height,
        string $title,
        string $subtitle,
        string $badge,
        string $footer,
        string $hexColor,
        string $seedKey,
        string $motifCategory = 'Others',
    ): string {
        if (! extension_loaded('gd')) {
            throw new RuntimeException('Ekstensi PHP GD wajib aktif untuk menghasilkan aset PNG seeder.');
        }

        $image = imagecreatetruecolor($width, $height);
        if ($image === false) {
            throw new RuntimeException('Gagal membuat kanvas GD.');
        }

        imagealphablending($image, true);
        imagesavealpha($image, true);

        [$baseR, $baseG, $baseB] = $this->hexToRgb($hexColor);
        $darkR = (int) max(10, $baseR * 0.22);
        $darkG = (int) max(12, $baseG * 0.22);
        $darkB = (int) max(20, $baseB * 0.28);

        $accentR = (int) min(255, $baseR + 65);
        $accentG = (int) min(255, $baseG + 45);
        $accentB = (int) min(255, $baseB + 75);

        // Gradasi vertikal halus
        for ($y = 0; $y < $height; $y++) {
            $ratio = $y / max(1, $height - 1);
            $r = (int) round($baseR * (1 - $ratio) + $darkR * $ratio);
            $g = (int) round($baseG * (1 - $ratio) + $darkG * $ratio);
            $b = (int) round($baseB * (1 - $ratio) + $darkB * $ratio);
            $lineColor = imagecolorallocate($image, $r, $g, $b);
            imageline($image, 0, $y, $width, $y, $lineColor);
        }

        // Pola grid tipis
        $gridColor = imagecolorallocatealpha($image, 255, 255, 255, 118);
        $step = (int) max(48, round($width / 16));
        for ($x = $step; $x < $width; $x += $step) {
            imageline($image, $x, 0, $x, $height, $gridColor);
        }
        for ($y = $step; $y < $height; $y += $step) {
            imageline($image, 0, $y, $width, $y, $gridColor);
        }

        // Dekorasi geometris deterministik dari hash
        $hashInt = abs(crc32($seedKey));
        $orb1Color = imagecolorallocatealpha($image, $accentR, $accentG, $accentB, 88);
        $orb2Color = imagecolorallocatealpha($image, 255, 255, 255, 108);
        $motifLine = imagecolorallocatealpha($image, 255, 255, 255, 65);
        $motifAccent = imagecolorallocatealpha($image, $accentR, $accentG, $accentB, 40);

        $cx1 = (int) ($width * (0.72 + (($hashInt % 14) / 100)));
        $cy1 = (int) ($height * (0.22 + ((($hashInt >> 4) % 14) / 100)));
        $rad1 = (int) (min($width, $height) * 0.48);
        imagefilledellipse($image, $cx1, $cy1, $rad1, $rad1, $orb1Color);

        $cx2 = (int) ($width * (0.14 + ((($hashInt >> 8) % 12) / 100)));
        $cy2 = (int) ($height * (0.80 + ((($hashInt >> 12) % 10) / 100)));
        $rad2 = (int) (min($width, $height) * 0.34);
        imagefilledellipse($image, $cx2, $cy2, $rad2, $rad2, $orb2Color);

        // Panel kartu transparan untuk keterbacaan teks & ilustrasi kategori
        $padX = (int) round($width * 0.075);
        $padY = (int) round($height * 0.085);
        $cardFill = imagecolorallocatealpha($image, 10, 14, 26, 62);
        $cardBorder = imagecolorallocatealpha($image, 255, 255, 255, 92);
        imagefilledrectangle($image, $padX, $padY, $width - $padX, $height - $padY, $cardFill);
        imagerectangle($image, $padX, $padY, $width - $padX, $height - $padY, $cardBorder);

        // Ilustrasi vektor khusus per kategori di sudut kanan atas/tengah kartu
        $this->drawCategoryMotif($image, $motifCategory, $width, $height, $motifLine, $motifAccent, $hashInt);

        $white = imagecolorallocate($image, 255, 255, 255);
        $softWhite = imagecolorallocate($image, 214, 224, 238);
        $badgeBg = imagecolorallocate($image, $baseR, $baseG, $baseB);
        $accentLineCol = imagecolorallocate($image, $accentR, $accentG, $accentB);

        $innerLeft = $padX + (int) round($width * 0.055);
        $innerRight = $width - $padX - (int) round($width * 0.055);
        $maxTextWidth = max(220, $innerRight - $innerLeft);

        $fontBold = $this->resolveFontPath(bold: true);
        $fontRegular = $this->resolveFontPath(bold: false);

        if ($fontBold !== null) {
            $badgeSize = (int) round($width * 0.017);
            $badgeBox = imagettfbbox($badgeSize, 0, $fontBold, $badge);
            $badgeW = $badgeBox ? abs($badgeBox[2] - $badgeBox[0]) : 160;
            $badgeH = $badgeBox ? abs($badgeBox[7] - $badgeBox[1]) : 22;

            $badgeTop = $padY + (int) round($height * 0.065);
            imagefilledrectangle(
                $image,
                $innerLeft,
                $badgeTop,
                $innerLeft + $badgeW + 32,
                $badgeTop + $badgeH + 20,
                $badgeBg
            );
            imagettftext($image, $badgeSize, 0, $innerLeft + 16, $badgeTop + $badgeH + 9, $white, $fontBold, $badge);

            $titleSize = $width >= 1000 ? 44 : 38;
            $titleWidthLimit = $width >= 1000 ? (int) ($maxTextWidth * 0.68) : $maxTextWidth;
            $lines = $this->wrapTtfText($title, $fontBold, $titleSize, $titleWidthLimit, 4);
            $lineHeight = (int) round($titleSize * 1.38);
            $startY = $width >= 1000
                ? (int) round($height * 0.43 - ((count($lines) - 1) * $lineHeight * 0.30))
                : (int) round($height * 0.48 - ((count($lines) - 1) * $lineHeight * 0.25));

            foreach ($lines as $idx => $line) {
                imagettftext($image, $titleSize, 0, $innerLeft, $startY + ($idx * $lineHeight), $white, $fontBold, $line);
            }

            $afterTitleY = $startY + (count($lines) * $lineHeight);
            imagefilledrectangle($image, $innerLeft, $afterTitleY - 12, $innerLeft + 96, $afterTitleY - 6, $accentLineCol);

            if ($subtitle !== '') {
                $subFont = $fontRegular ?? $fontBold;
                $subSize = $width >= 1000 ? 18 : 17;
                $subLines = $this->wrapTtfText($subtitle, $subFont, $subSize, $titleWidthLimit, 3);
                $subLineH = (int) round($subSize * 1.5);
                foreach ($subLines as $sIdx => $sLine) {
                    imagettftext($image, $subSize, 0, $innerLeft, $afterTitleY + 26 + ($sIdx * $subLineH), $softWhite, $subFont, $sLine);
                }
            }

            $footerSize = (int) round($width * 0.0145);
            $footerFont = $fontRegular ?? $fontBold;
            $footerY = $height - $padY - (int) round($height * 0.055);
            imagettftext($image, $footerSize, 0, $innerLeft, $footerY, $softWhite, $footerFont, $footer);
        } else {
            imagestring($image, 5, $innerLeft, $padY + 36, $badge, $softWhite);
            $wrapped = explode("\n", wordwrap($title, 28, "\n", true));
            foreach ($wrapped as $idx => $line) {
                imagestring($image, 5, $innerLeft, (int) ($height * 0.42) + ($idx * 24), $line, $white);
            }
            imagestring($image, 3, $innerLeft, $height - $padY - 40, $footer, $softWhite);
        }

        ob_start();
        imagepng($image, null, 6);
        $binary = ob_get_clean();
        imagedestroy($image);

        if (! is_string($binary) || $binary === '') {
            throw new RuntimeException('Gagal mengodekan gambar PNG.');
        }

        return $binary;
    }

    private function drawCategoryMotif($image, string $category, int $w, int $h, int $lineCol, int $accCol, int $hash): void
    {
        $cx = $w >= 1000 ? (int) ($w * 0.76) : (int) ($w * 0.68);
        $cy = $w >= 1000 ? (int) ($h * 0.48) : (int) ($h * 0.25);
        $sz = $w >= 1000 ? 130 : 105;

        imagesetthickness($image, 2);

        switch ($category) {
            case 'Cybersecurity':
                // Shield hexagon + inner lock rings
                $pts = [$cx, $cy - $sz, $cx + (int) ($sz * 0.85), $cy - (int) ($sz * 0.45), $cx + (int) ($sz * 0.7), $cy + (int) ($sz * 0.5), $cx, $cy + $sz, $cx - (int) ($sz * 0.7), $cy + (int) ($sz * 0.5), $cx - (int) ($sz * 0.85), $cy - (int) ($sz * 0.45)];
                imagepolygon($image, $pts, $lineCol);
                imageellipse($image, $cx, $cy, $sz, $sz, $accCol);
                imagefilledellipse($image, $cx, $cy, 22, 22, $lineCol);
                break;

            case 'UI/UX':
                // Layered UI mockup cards
                imagerectangle($image, $cx - $sz, $cy - (int) ($sz * 0.7), $cx + $sz, $cy + (int) ($sz * 0.7), $lineCol);
                imageline($image, $cx - $sz, $cy - (int) ($sz * 0.4), $cx + $sz, $cy - (int) ($sz * 0.4), $lineCol);
                imagefilledrectangle($image, $cx - (int) ($sz * 0.8), $cy - (int) ($sz * 0.2), $cx - (int) ($sz * 0.1), $cy + (int) ($sz * 0.45), $accCol);
                imagerectangle($image, $cx + (int) ($sz * 0.05), $cy - (int) ($sz * 0.2), $cx + (int) ($sz * 0.8), $cy + (int) ($sz * 0.1), $lineCol);
                imagerectangle($image, $cx + (int) ($sz * 0.05), $cy + (int) ($sz * 0.2), $cx + (int) ($sz * 0.8), $cy + (int) ($sz * 0.45), $lineCol);
                break;

            case 'Internet Of Things':
            case 'Automation System':
                // Connected sensor nodes / circuit graph
                $nodes = [
                    [$cx, $cy],
                    [$cx - $sz, $cy - (int) ($sz * 0.55)],
                    [$cx + $sz, $cy - (int) ($sz * 0.45)],
                    [$cx - (int) ($sz * 0.75), $cy + (int) ($sz * 0.65)],
                    [$cx + (int) ($sz * 0.8), $cy + (int) ($sz * 0.6)],
                ];
                foreach ($nodes as $idx => [$nx, $ny]) {
                    if ($idx > 0) {
                        imageline($image, $cx, $cy, $nx, $ny, $lineCol);
                    }
                    imagefilledellipse($image, $nx, $ny, $idx === 0 ? 34 : 18, $idx === 0 ? 34 : 18, $accCol);
                    imageellipse($image, $nx, $ny, $idx === 0 ? 48 : 26, $idx === 0 ? 48 : 26, $lineCol);
                }
                break;

            case 'Photography':
            case 'Videography':
                // Camera lens aperture concentric rings
                imageellipse($image, $cx, $cy, $sz * 2, $sz * 2, $lineCol);
                imageellipse($image, $cx, $cy, (int) ($sz * 1.45), (int) ($sz * 1.45), $accCol);
                imageellipse($image, $cx, $cy, (int) ($sz * 0.85), (int) ($sz * 0.85), $lineCol);
                for ($i = 0; $i < 6; $i++) {
                    $a = deg2rad($i * 60 + ($hash % 30));
                    imageline($image, $cx + (int) (cos($a) * $sz * 0.42), $cy + (int) (sin($a) * $sz * 0.42), $cx + (int) (cos($a + 0.5) * $sz * 0.95), $cy + (int) (sin($a + 0.5) * $sz * 0.95), $lineCol);
                }
                break;

            case '3D':
            case 'Game Dev':
                // Isometric wireframe cube
                $dx = (int) ($sz * 0.86);
                $dy = (int) ($sz * 0.48);
                $top = [$cx, $cy - $sz, $cx + $dx, $cy - $dy, $cx, $cy, $cx - $dx, $cy - $dy];
                imagepolygon($image, $top, $lineCol);
                imageline($image, $cx - $dx, $cy - $dy, $cx - $dx, $cy + $dy, $lineCol);
                imageline($image, $cx + $dx, $cy - $dy, $cx + $dx, $cy + $dy, $lineCol);
                imageline($image, $cx, $cy, $cx, $cy + $sz, $lineCol);
                imageline($image, $cx - $dx, $cy + $dy, $cx, $cy + $sz, $lineCol);
                imageline($image, $cx + $dx, $cy + $dy, $cx, $cy + $sz, $lineCol);
                imagefilledellipse($image, $cx, $cy, 16, 16, $accCol);
                break;

            default:
                // Kinetic wave + geometric rings
                imageellipse($image, $cx, $cy, (int) ($sz * 1.7), (int) ($sz * 1.7), $lineCol);
                imageellipse($image, $cx - 24, $cy + 16, (int) ($sz * 1.1), (int) ($sz * 1.1), $accCol);
                $prevX = $cx - $sz;
                $prevY = $cy;
                for ($x = $cx - $sz; $x <= $cx + $sz; $x += 12) {
                    $t = ($x - ($cx - $sz)) / max(1, $sz * 2);
                    $y = (int) ($cy + sin($t * 4 * M_PI + ($hash % 6)) * ($sz * 0.35));
                    if ($x > $cx - $sz) {
                        imageline($image, $prevX, $prevY, $x, $y, $lineCol);
                    }
                    $prevX = $x;
                    $prevY = $y;
                }
                break;
        }

        imagesetthickness($image, 1);
    }

    /**
     * @return list<string>
     */
    private function wrapTtfText(string $text, string $fontPath, int $fontSize, int $maxWidth, int $maxLines = 5): array
    {
        $words = preg_split('/\s+/', trim($text)) ?: [];
        $lines = [];
        $current = '';

        foreach ($words as $word) {
            $candidate = $current === '' ? $word : $current.' '.$word;
            $box = imagettfbbox($fontSize, 0, $fontPath, $candidate);
            $width = $box ? abs($box[2] - $box[0]) : 0;

            if ($width <= $maxWidth || $current === '') {
                $current = $candidate;
            } else {
                $lines[] = $current;
                $current = $word;
            }
        }

        if ($current !== '') {
            $lines[] = $current;
        }

        return array_slice($lines, 0, $maxLines);
    }

    private function resolveFontPath(bool $bold): ?string
    {
        $candidates = $bold
            ? [
                'C:\Windows\Fonts\segoeuib.ttf',
                'C:\Windows\Fonts\arialbd.ttf',
                '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',
                '/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf',
            ]
            : [
                'C:\Windows\Fonts\segoeui.ttf',
                'C:\Windows\Fonts\arial.ttf',
                '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',
                '/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf',
            ];

        foreach ($candidates as $path) {
            if (is_file($path)) {
                return $path;
            }
        }

        return null;
    }

    /**
     * @return array{0: int, 1: int, 2: int}
     */
    private function hexToRgb(string $hex): array
    {
        $clean = ltrim(trim($hex), '#');
        if (strlen($clean) !== 6 || ! ctype_xdigit($clean)) {
            return [109, 40, 217];
        }

        return [
            hexdec(substr($clean, 0, 2)),
            hexdec(substr($clean, 2, 2)),
            hexdec(substr($clean, 4, 2)),
        ];
    }

    private function detectMime(string $absolutePath): string
    {
        if (! is_file($absolutePath)) {
            return '';
        }

        $finfo = finfo_open(FILEINFO_MIME_TYPE);
        if ($finfo === false) {
            return '';
        }

        $mime = (string) finfo_file($finfo, $absolutePath);
        finfo_close($finfo);

        return $mime;
    }

    private function assertValidMime(string $absolutePath, string $expectedMime): void
    {
        $actual = $this->detectMime($absolutePath);
        if ($actual !== $expectedMime) {
            throw new RuntimeException(
                "MIME file {$absolutePath} tidak sesuai: diharapkan {$expectedMime}, terbaca '{$actual}'."
            );
        }
    }
}
