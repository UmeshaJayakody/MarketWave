import React from 'react';

export default function HeroSection() {
    return (
        <div>
            <div className="flex flex-wrap w-full text-center min-w-[400px]">
                {/* Left Half */}
                <div className="w-full md:w-1/2 pb-4">
                    <p className="text-gray-200 text-[40px] pt-20">
                        Welcome to MarketWave
                    </p>
                    <p className="text-gray-200 text-[13px] m-5 mt-2">
                        MarketWave is your go-to online marketplace for buying and selling vehicles with ease.
                    </p>
                    <p className="text-gray-200 text-[20px] mb-5 mt-20">
                        Advertise your car
                    </p>
                    <button className="px-4 py-2 bg-white text-black rounded-lg hover:bg-gray-100 transition">
                        Advertise now
                    </button>
                </div>

                {/* Right Half */}
                <div className="w-full md:w-1/2">
                    <img
                        className="w-full object-contain max-h-[500px]"
                        src="/image/herS_Right.gif"
                        alt="Background"
                    />
                </div>
            </div>
        </div>
    );
}
