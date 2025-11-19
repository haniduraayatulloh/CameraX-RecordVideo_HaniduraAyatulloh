# CameraX-RecordVideo_HaniduraAyatulloh
# Proyek Aplikasi Kamera Sederhana

Aplikasi ini adalah contoh implementasi kamera menggunakan **CameraX** dan **Jetpack Compose**. Pengguna dapat mengambil foto, merekam video, mengganti kamera (depan/belakang), dan menyalakan/mematikan flash.

## Penjelasan Teknis

Berikut adalah penjelasan mengenai beberapa alur teknis utama dalam aplikasi ini.

### 1. Alur Izin (Permissions Flow)

Aplikasi memerlukan izin dari pengguna untuk mengakses kamera, merekam audio, dan menyimpan file.

1.  **Deklarasi di Manifest**: Izin yang diperlukan (`CAMERA`, `RECORD_AUDIO`, `WRITE_EXTERNAL_STORAGE`) dideklarasikan terlebih dahulu di dalam file `AndroidManifest.xml`.

2.  **Permintaan Saat Runtime**: Saat aplikasi pertama kali dibuka, aplikasi akan memeriksa apakah izin-izin tersebut sudah diberikan oleh pengguna.
    *   Kami menggunakan `rememberLauncherForActivityResult` dengan `ActivityResultContracts.RequestMultiplePermissions` di dalam Composable.
    *   Jika izin belum diberikan, sebuah dialog sistem akan muncul untuk meminta persetujuan pengguna.
    *   Tampilan utama yang berisi pratinjau kamera dan tombol-tombol kontrol hanya akan ditampilkan **setelah** semua izin yang diperlukan telah diberikan oleh pengguna.

### 2. Penyimpanan ke MediaStore

Foto dan video yang diambil oleh pengguna tidak disimpan di dalam data internal aplikasi, melainkan di penyimpanan bersama perangkat (galeri) agar mudah diakses. Proses ini ditangani oleh `MediaStore` API.

#### Untuk Foto:
1.  **Membuat Metadata**: Saat tombol "Ambil Foto" ditekan, aplikasi membuat sebuah `ContentValues` yang berisi informasi tentang file gambar, seperti nama file (`DISPLAY_NAME`), tipe MIME (`image/jpeg`), dan lokasi penyimpanan relatif (`DCIM/PraktikumBab9`).
2.  **Mendapatkan URI**: `ContentResolver` digunakan untuk membuat entri baru di `MediaStore.Images.Media.EXTERNAL_CONTENT_URI`. Sebagai hasilnya, sistem akan memberikan sebuah URI unik untuk file gambar yang akan dibuat.
3.  **Pengambilan Gambar**: URI yang didapat dari langkah sebelumnya kemudian dimasukkan ke dalam `ImageCapture.OutputFileOptions` dan diteruskan ke fungsi `imageCapture.takePicture()`. CameraX kemudian akan mengambil gambar dan menyimpannya langsung ke URI tersebut.
4.  **Notifikasi**: Setelah gambar berhasil disimpan, sebuah notifikasi `Toast` akan muncul di layar untuk memberitahu pengguna.

#### Untuk Video:
Prosesnya mirip dengan foto, namun menggunakan `MediaStore.Video.Media.EXTERNAL_CONTENT_URI` dan `MediaStoreOutputOptions` saat memulai perekaman.

### 3. Penanganan Rotasi Layar

Menangani rotasi dengan benar sangat penting agar orientasi pratinjau kamera dan hasil foto/video tidak terbalik.

1.  **State di Jetpack Compose**: Sebagian besar state UI (seperti status flash atau status perekaman) dikelola menggunakan `remember` dan `rememberSaveable`. Ini membantu Compose untuk secara otomatis menyimpan dan memulihkan state tersebut saat terjadi perubahan konfigurasi seperti rotasi.

2.  **Orientasi Pratinjau**: `PreviewView` dari CameraX yang diintegrasikan ke dalam Compose secara otomatis menangani adaptasi pratinjau kamera saat layar diputar, karena ia terikat pada siklus hidup (lifecycle) dari Composable.

3.  **Orientasi Hasil Foto/Video**: CameraX cukup pintar untuk menangani orientasi. Properti `targetRotation` pada `ImageCapture` dan `Recorder` diperbarui sesuai dengan rotasi perangkat. Ini memastikan bahwa meskipun pengguna memutar perangkatnya, foto atau video yang dihasilkan akan memiliki orientasi yang benar (tidak miring atau terbalik).
