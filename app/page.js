import Search from "@/components/Search"
import HeroSection from "@components/HeroSection"
import Slider from "@components/Slider"

export default function Home() {
  return (
    <>
      <div className="relative w-full h-screen overflow-hidden">
      <Slider />
        <h1 className={`text-white text-4xl text-center mt-7 mb-5 ml-5 mr-5`}>Find Your Dream Vehicle</h1>
        <Search />
        
      </div>
    </>
  )
}

