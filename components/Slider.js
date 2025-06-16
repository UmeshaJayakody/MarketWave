'use client';
import React, { useState, useEffect, useRef } from 'react';

export default function Slider() {
  const slides = [
    {
      id: 1,
      image: '/image/slider/slide1.jpg',
      caption: 'Welcome to MarketWave!',
    },
    {
      id: 2,
      image: '/image/slider/slide2.jpg',
      caption: 'Discover Your Dream Vehicle!',
    },
    {
      id: 3,
      image: '/image/slider/slide3.jpg',
      caption: 'Explore Our Wide Selection!',
    },
    {
      id: 4,
      image: '/image/slider/slide4.jpg',
      caption: 'Find Your Perfect Match!',
    },
    {
      id: 5,
      image: '/image/slider/slide5.jpg',
      caption: 'Join the MarketWave Community!',
    },
    {
      id: 6,
      image: '/image/slider/slide6.jpg',
      caption: 'Experience Seamless Transactions!',
    },
    {
      id: 7,
      image: '/image/slider/slide7.jpg',
      caption: 'Your Journey Starts Here!',
    }
,
    {
      id: 8,
      image: '/image/slider/slide8.jpg',
      caption: 'Unleash Your Adventure!',
    },
    {
      id: 9,
      image: '/image/slider/slide9.jpg',
      caption: 'Drive Your Dreams!',
    },
    {
      id: 10,
      image: '/image/slider/slide10.jpg',
      caption: 'Your Adventure Awaits!',
    }
    ,{
      id : 11,
      image: '/image/slider/slide11.jpg',
      caption: 'Explore the World with Us!',
    }
    ,{
      id: 12,
      image: '/image/slider/slide12.jpg',
      caption: 'Find Your Next Ride Today!',
    }

  ];

  const [current, setCurrent] = useState(0);
  const intervalRef = useRef(null); 

  const startTimer = () => {
    intervalRef.current = setInterval(() => {
      setCurrent((prev) => (prev + 1) % slides.length);
    }, 8000);
  };

  const handleDotClick = (index) => {
    if (intervalRef.current) clearInterval(intervalRef.current);
    setCurrent(index);
    startTimer();
  };

  useEffect(() => {
    startTimer();
    return () => {
      if (intervalRef.current) clearInterval(intervalRef.current);
    };
  }, []);

  return (
    <div className="relative w-full h-[300px] sm:h-[400px] md:h-[500px] overflow-hidden">
      {slides.map((slide, index) => (
        <div key={slide.id} className="absolute top-0 left-0 w-full h-full">
          {slide.image && (
            <img
              src={slide.image}
              alt={`Slide ${index + 1}`}
              className={`w-full h-full object-cover transition-opacity duration-700 ease-in-out ${
                current === index ? 'opacity-100 z-10' : 'opacity-0 z-0'
              }`}
            />
          )}

          {current === index && (
            <div className="absolute bottom-0 left-0 right-0 bg-tranceparent bg-opacity-40 text-white text-center py-4 mb-4">
              <p className="text-lg font-bold">{slide.caption}</p>
              
            </div>
            
          )}
        </div>
      ))}

      {/* Navigation Dots */}
      <div className="absolute bottom-4 left-1/2 transform -translate-x-1/2 flex space-x-2 sm:space-x-1">
        {slides.map((_, index) => (
          <button
            key={index}
            onClick={() => handleDotClick(index)}
            className={`w-5 h-1 rounded-full ${
              current === index ? 'bg-white' : 'bg-gray-500'
            }`}
          ></button>
        ))}
      </div>
    </div>
  );
}
