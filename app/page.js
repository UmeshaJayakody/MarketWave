import Search from "@/components/Search";
export default function Home() {
  return (
    <>
    <div className="w-full min-w-[400px] bg-white/10 backdrop-blur-lg shadow-md">
      {/* Video Background */}
      <video
        className=""
        src="/video/background.webm" // Replace with your video file path
        autoPlay
        muted
        playsInline // Ensures compatibility with mobile devices
      />
    </div>
    <div>
      <Search />
    </div>
    </>
  );
}
