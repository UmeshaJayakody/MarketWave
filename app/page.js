import Search from "@/components/Search"
import Footer from "@components/Footer"
import HeroSection from "@components/HeroSection"
import Slider from "@components/Slider"

export default function Home() {
  return (
    <>
      <div className="relative min-w-[400px] w-full h-screen overflow-hidden">
      <Slider />
        <h1 className={`text-gray-100 text-xl text-center mt-7 mb-10`}>Find Your Dream Vehicle</h1>
        <Search />
      </div>
      <Footer />
    </>
  )
}

