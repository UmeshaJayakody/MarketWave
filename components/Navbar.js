'use client'
import { useState } from 'react'
import React from 'react'
import Image from 'next/image'
import logo from '../public/image/logo-white.svg'
import { usePathname } from 'next/navigation'

import { FaMessage } from "react-icons/fa6"
import { FaUser } from "react-icons/fa"
import { TiThMenu } from "react-icons/ti"

const MenuItems = [
  { id: 1, title: 'Home', path: '/' },
  { id: 2, title: 'Brands', path: '/brands' },
  { id: 3, title: 'Showrooms', path: '/showrooms' },
  { id: 4, title: 'Blogs', path: '/blogs' },
  { id: 5, title: 'Services', path: '/services' },
  { id: 6, title: 'Allads', path: '/all' }
]

export default function Navbar() {
  const [isOpen, setIsOpen] = useState(false)
  const pathname = usePathname()

  return (
    <nav className="w-full min-w-[400px] bg-white/10 backdrop-blur-lg shadow-md">
      <div className="flex items-center justify-between px-4 py-4 md:px-6">
        {/* Logo + Text */}
        <div className="flex items-center space-x-3 mr-10">
          <div className="w-10 h-10 relative">
            <Image src={logo} alt="Logo" fill className="object-contain" />
          </div>
          <h1 className="text-white text-xl sm:text-2xl font-bold">
            MarketWave
          </h1>
        </div>

        {/* Desktop Menu */}
        <div className="hidden lg:flex space-x-6">
          {MenuItems.map((item) => {
            const isActive = pathname === item.path
            return (
              <a
                key={item.id}
                href={item.path}
                className={`text-white text-base font-bold hover:text-gray-300 transition-colors border-b-2 ${
                  isActive ? 'border-white' : 'border-transparent'
                }`}
              >
                {item.title}
              </a>
            )
          })}
        </div>

        {/* Icons and Hamburger */}
        <div className="flex items-center gap-10">
          <button className="text-white text-xl hover:text-gray-300">
            <FaUser />
          </button>
          <button className="text-white text-xl hover:text-gray-300">
            <FaMessage />
          </button>
          {/* Hamburger for Mobile */}
          <div className="lg:hidden">
            <button onClick={() => setIsOpen(!isOpen)} className="text-white text-2xl hover:text-gray-300 p-2">
              <TiThMenu />
            </button>
          </div>
        </div>
      </div>

      {/* Mobile Menu */}
      {isOpen && (
        <div className="md:hidden bg-white/10 backdrop-blur-lg shadow-md backdrop-blur-lg transition-all duration-300 ease-in-out">
          <ul className="flex flex-col items-center gap-4 py-4  bg-white/10 backdrop-blur-lg shadow-md">
            {MenuItems.map((item) => {
              const isActive = pathname === item.path
              return (
                <li key={item.id}>
                  <a
                    href={item.path}
                    className={`text-white text-base font-semibold hover:text-gray-300 transition-colors border-b-2 ${
                      isActive ? 'border-white' : 'border-transparent'
                    }`}
                  >
                    {item.title}
                  </a>
                </li>
              )
            })}
          </ul>
        </div>
      )}
    </nav>
  )
}
